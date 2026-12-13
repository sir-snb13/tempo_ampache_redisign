package com.cappielloantonio.tempo.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import com.cappielloantonio.tempo.App
import com.cappielloantonio.tempo.util.Preferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

object OfflineScrobbleManager {
    private const val TAG = "OfflineScrobbleManager"
    private const val FILE_NAME = "offline_scrobbles.json"
    private const val DEDUP_WINDOW_MS = 30_000L
    private const val MAX_QUEUE_SIZE = 2000

    data class PendingScrobble(
        val uuid: String,
        val serverId: String,
        val songId: String,
        val playedAtMs: Long
    )

    private val gson = Gson()
    private val executor = Executors.newSingleThreadExecutor()
    private val initialized = AtomicBoolean(false)
    private val flushing = AtomicBoolean(false)
    private val fileLock = Any()
    private val recentlySent = ConcurrentHashMap<String, Long>()

    @Volatile
    private var appContext: Context? = null

    @JvmStatic
    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (!initialized.compareAndSet(false, true)) return

        registerNetworkCallback(ctx)
        flushAsync()
    }

    @JvmStatic
    fun enqueuePlay(songId: String?) {
        if (songId.isNullOrBlank()) return
        val ctx = appContext ?: App.getContext() ?: return
        val serverId = Preferences.getServerId() ?: return
        val nowMs = System.currentTimeMillis()

        executor.execute {
            val dedupKey = "$serverId|$songId"
            val lastSent = recentlySent[dedupKey]
            if (lastSent != null && kotlin.math.abs(nowMs - lastSent) < DEDUP_WINDOW_MS) {
                Log.d(TAG, "Skipping duplicate scrobble (recently sent): $songId")
                return@execute
            }

            synchronized(fileLock) {
                val queue = readQueueLocked(ctx)
                val duplicateInQueue = queue.any {
                    it.serverId == serverId &&
                        it.songId == songId &&
                        kotlin.math.abs(nowMs - it.playedAtMs) < DEDUP_WINDOW_MS
                }
                if (duplicateInQueue) {
                    Log.d(TAG, "Skipping duplicate scrobble (already queued): $songId")
                    return@execute
                }

                queue.add(
                    PendingScrobble(
                        uuid = UUID.randomUUID().toString(),
                        serverId = serverId,
                        songId = songId,
                        playedAtMs = nowMs
                    )
                )
                while (queue.size > MAX_QUEUE_SIZE) {
                    queue.removeAt(0)
                }
                writeQueueLocked(ctx, queue)
            }

            flushInternal(ctx)
        }
    }

    @JvmStatic
    fun flushAsync() {
        val ctx = appContext ?: App.getContext() ?: return
        executor.execute {
            flushInternal(ctx)
        }
    }

    @JvmStatic
    fun getPendingCount(): Int {
        val ctx = appContext ?: App.getContext() ?: return 0
        synchronized(fileLock) {
            return readQueueLocked(ctx).size
        }
    }

    private fun flushInternal(ctx: Context) {
        if (!flushing.compareAndSet(false, true)) return
        try {
            if (!isNetworkAvailable(ctx)) return
            val activeServerId = Preferences.getServerId() ?: return

            val toSend: List<PendingScrobble> = synchronized(fileLock) {
                readQueueLocked(ctx)
                    .filter { it.serverId == activeServerId }
                    .sortedBy { it.playedAtMs }
            }
            if (toSend.isEmpty()) return

            Log.d(TAG, "Flushing ${toSend.size} pending scrobble(s) for server $activeServerId")
            val annotationClient = App.getSubsonicClientInstance(false).getMediaAnnotationClient()

            for (item in toSend) {
                if (!isNetworkAvailable(ctx)) break
                if (Preferences.getServerId() != activeServerId) break

                try {
                    val response = annotationClient.scrobble(item.songId, true, item.playedAtMs).execute()
                    val body = response.body()?.subsonicResponse
                    val errorCode = body?.error?.code

                    if (response.isSuccessful && body != null && body.status != "failed") {
                        removeByUuid(ctx, item.uuid)
                        recentlySent["${item.serverId}|${item.songId}"] = item.playedAtMs
                    } else if (response.code() == 404 || errorCode == 70 || errorCode == 4704) {
                        // Permanent error (track deleted on server) — drop so queue isn't blocked
                        Log.w(TAG, "Dropping permanently invalid scrobble ${item.songId} (code=$errorCode, http=${response.code()})")
                        removeByUuid(ctx, item.uuid)
                    } else {
                        // Temporary server error — keep remaining items for retry
                        Log.w(TAG, "Temporary scrobble failure (http=${response.code()}, err=$errorCode), pausing flush")
                        break
                    }
                } catch (e: Exception) {
                    Log.d(TAG, "Network error flushing scrobbles, will retry when online: ${e.message}")
                    break
                }
            }
        } finally {
            flushing.set(false)
        }
    }

    private fun removeByUuid(ctx: Context, uuid: String) {
        synchronized(fileLock) {
            val queue = readQueueLocked(ctx)
            if (queue.removeAll { it.uuid == uuid }) {
                writeQueueLocked(ctx, queue)
            }
        }
    }

    private fun readQueueLocked(ctx: Context): MutableList<PendingScrobble> {
        val file = File(ctx.filesDir, FILE_NAME)
        if (!file.exists()) return mutableListOf()
        return try {
            val text = file.readText(Charsets.UTF_8)
            val type = object : TypeToken<MutableList<PendingScrobble>>() {}.type
            gson.fromJson<MutableList<PendingScrobble>>(text, type) ?: mutableListOf()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read offline scrobbles file", e)
            mutableListOf()
        }
    }

    private fun writeQueueLocked(ctx: Context, queue: List<PendingScrobble>) {
        val file = File(ctx.filesDir, FILE_NAME)
        val tmp = File(ctx.filesDir, "$FILE_NAME.tmp")
        try {
            tmp.writeText(gson.toJson(queue), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(gson.toJson(queue), Charsets.UTF_8)
                tmp.delete()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist offline scrobbles file", e)
        }
    }

    private fun isNetworkAvailable(ctx: Context): Boolean {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun registerNetworkCallback(ctx: Context) {
        try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    flushAsync()
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    if (networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                        flushAsync()
                    }
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "Could not register network callback for offline scrobbles", e)
        }
    }
}
