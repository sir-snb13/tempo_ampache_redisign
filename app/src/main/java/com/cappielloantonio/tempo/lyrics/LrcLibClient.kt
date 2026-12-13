package com.cappielloantonio.tempo.lyrics

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.LruCache
import com.cappielloantonio.tempo.subsonic.models.Child
import com.cappielloantonio.tempo.subsonic.models.Line
import com.cappielloantonio.tempo.subsonic.models.LyricsList
import com.cappielloantonio.tempo.subsonic.models.StructuredLyrics
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

object LrcLibClient {
    private const val TAG = "LrcLibClient"
    private val LRC_LINE_PATTERN = Pattern.compile("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?](.*)")

    private val executor = Executors.newCachedThreadPool()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val gson = Gson()
    private val cache = LruCache<String, LyricsResult>(150)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    data class LrcLibResponse(
        @SerializedName("syncedLyrics") val syncedLyrics: String? = null,
        @SerializedName("plainLyrics") val plainLyrics: String? = null,
        @SerializedName("instrumental") val instrumental: Boolean? = null
    )

    data class LyricsResult(
        val syncedLyricsList: LyricsList?,
        val plainLyrics: String?
    )

    interface Callback {
        fun onResult(syncedLyricsList: LyricsList?, plainLyrics: String?)
    }

    @JvmStatic
    fun fetchLyrics(song: Child?, callback: Callback) {
        if (song == null || song.title.isNullOrBlank()) {
            callback.onResult(null, null)
            return
        }

        val title = cleanQuery(song.title!!)
        val artist = cleanQuery(song.artist ?: "")
        val album = cleanQuery(song.album ?: "")
        val duration = song.duration ?: 0
        val cacheKey = "${artist.lowercase()}|${title.lowercase()}"

        val cached = cache.get(cacheKey)
        if (cached != null) {
            callback.onResult(cached.syncedLyricsList, cached.plainLyrics)
            return
        }

        executor.execute {
            val result = try {
                var dto = fetchExact(title, artist, album, duration)
                if (dto == null || (dto.syncedLyrics.isNullOrBlank() && dto.plainLyrics.isNullOrBlank())) {
                    dto = fetchSearch(title, artist)
                }

                if (dto != null) {
                    val synced = parseLrcToLyricsList(dto.syncedLyrics, song.artist, song.title)
                    val plain = dto.plainLyrics?.takeIf { it.isNotBlank() }
                    LyricsResult(synced, plain)
                } else {
                    LyricsResult(null, null)
                }
            } catch (e: Exception) {
                Log.w(TAG, "LRCLIB fetch failed: ${e.message}")
                LyricsResult(null, null)
            }

            cache.put(cacheKey, result)
            mainHandler.post {
                callback.onResult(result.syncedLyricsList, result.plainLyrics)
            }
        }
    }

    private fun fetchExact(title: String, artist: String, album: String, duration: Int): LrcLibResponse? {
        val builder = Uri.parse("https://lrclib.net/api/get").buildUpon()
            .appendQueryParameter("track_name", title)
        if (artist.isNotBlank()) builder.appendQueryParameter("artist_name", artist)
        if (album.isNotBlank()) builder.appendQueryParameter("album_name", album)
        if (duration > 0) builder.appendQueryParameter("duration", duration.toString())

        val req = Request.Builder()
            .url(builder.build().toString())
            .header("User-Agent", "TempoAmpache/1.0 (https://github.com/CappielloAntonio/tempo)")
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            return gson.fromJson(body, LrcLibResponse::class.java)
        }
    }

    private fun fetchSearch(title: String, artist: String): LrcLibResponse? {
        val builder = Uri.parse("https://lrclib.net/api/search").buildUpon()
            .appendQueryParameter("track_name", title)
        if (artist.isNotBlank()) builder.appendQueryParameter("artist_name", artist)

        val req = Request.Builder()
            .url(builder.build().toString())
            .header("User-Agent", "TempoAmpache/1.0 (https://github.com/CappielloAntonio/tempo)")
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            val listType = object : TypeToken<List<LrcLibResponse>>() {}.type
            val list: List<LrcLibResponse> = gson.fromJson(body, listType) ?: return null
            return list.firstOrNull { !it.syncedLyrics.isNullOrBlank() }
                ?: list.firstOrNull { !it.plainLyrics.isNullOrBlank() }
        }
    }

    private fun cleanQuery(raw: String): String {
        return raw.replace(Regex("\\s*\\((feat\\.|ft\\.|remaster|deluxe).*?\\)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*\\[.*?]"), "")
            .trim()
    }

    private fun parseLrcToLyricsList(lrc: String?, artist: String?, title: String?): LyricsList? {
        if (lrc.isNullOrBlank()) return null
        val parsedLines = mutableListOf<Line>()

        for (rawLine in lrc.split("\n")) {
            val matcher = LRC_LINE_PATTERN.matcher(rawLine.trim())
            if (matcher.matches()) {
                val min = matcher.group(1)?.toIntOrNull() ?: 0
                val sec = matcher.group(2)?.toIntOrNull() ?: 0
                val fracStr = matcher.group(3)
                val millis = when (fracStr?.length) {
                    1 -> (fracStr.toIntOrNull() ?: 0) * 100
                    2 -> (fracStr.toIntOrNull() ?: 0) * 10
                    3 -> fracStr.toIntOrNull() ?: 0
                    else -> 0
                }
                val text = matcher.group(4)?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    val startMs = (min * 60 + sec) * 1000 + millis
                    parsedLines.add(Line().apply {
                        start = startMs
                        value = text
                    })
                }
            }
        }

        if (parsedLines.isEmpty()) return null
        parsedLines.sortBy { it.start ?: 0 }

        val structured = StructuredLyrics().apply {
            displayArtist = artist
            displayTitle = title
            synced = true
            line = parsedLines
        }
        return LyricsList().apply {
            structuredLyrics = listOf(structured)
        }
    }
}
