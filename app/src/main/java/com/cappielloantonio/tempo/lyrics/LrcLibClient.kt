package com.cappielloantonio.tempo.lyrics

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.util.LruCache
import com.cappielloantonio.tempo.subsonic.models.Child
import com.cappielloantonio.tempo.subsonic.models.Line
import com.cappielloantonio.tempo.subsonic.models.LyricsList
import com.cappielloantonio.tempo.subsonic.models.StructuredLyrics
import com.cappielloantonio.tempo.util.Preferences
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

object LrcLibClient {
    private const val TAG = "LrcLibClient"
    private const val DEFAULT_PROXY_ORIGIN = "https://music.snb13.site"
    private val LRC_LINE_PATTERN = Pattern.compile("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?](.*)")

    private val executor = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val gson = Gson()
    private val cache = LruCache<String, LyricsResult>(150)
    private val inFlight = ConcurrentHashMap<String, MutableList<Callback>>()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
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

    private fun resolveLrcLibBaseUrl(): String {
        val rawServer = Preferences.getServer()
        if (!rawServer.isNullOrBlank()) {
            try {
                val parsed = Uri.parse(rawServer.trim())
                val scheme = parsed.scheme
                val authority = parsed.encodedAuthority
                if (!scheme.isNullOrBlank() && !authority.isNullOrBlank()) {
                    return "$scheme://$authority/lrclib/api"
                }
            } catch (_: Exception) {
            }
        }
        return "$DEFAULT_PROXY_ORIGIN/lrclib/api"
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
        val durationSec = song.duration ?: 0
        val cacheKey = "${artist.lowercase()}|${title.lowercase()}"

        val cached = cache.get(cacheKey)
        if (cached != null) {
            callback.onResult(cached.syncedLyricsList, cached.plainLyrics)
            return
        }

        synchronized(inFlight) {
            val waiting = inFlight[cacheKey]
            if (waiting != null) {
                waiting.add(callback)
                return
            }
            inFlight[cacheKey] = mutableListOf(callback)
        }

        executor.execute {
            val lrcBase = resolveLrcLibBaseUrl()
            var hadNetworkError = false
            var result = LyricsResult(null, null)

            // 1. Primary: Self-hosted LRCLIB proxy (<server>/lrclib/api)
            try {
                var dto = fetchLrcLibExact(lrcBase, title, artist, album, durationSec)
                if (dto == null || (dto.syncedLyrics.isNullOrBlank() && dto.plainLyrics.isNullOrBlank())) {
                    dto = fetchLrcLibSearch(lrcBase, title, artist)
                }
                if ((dto == null || (dto.syncedLyrics.isNullOrBlank() && dto.plainLyrics.isNullOrBlank()))
                    && (artist.contains(",") || artist.contains("/"))
                ) {
                    val primaryArtist = artist.split(",", "/").firstOrNull()?.trim().orEmpty()
                    if (primaryArtist.isNotBlank() && primaryArtist != artist) {
                        dto = fetchLrcLibSearch(lrcBase, title, primaryArtist)
                    }
                }
                if (dto != null) {
                    val synced = parseLrcToLyricsList(dto.syncedLyrics, song.artist, song.title)
                    val plain = dto.plainLyrics?.takeIf { it.isNotBlank() }
                    result = LyricsResult(synced, plain)
                }
            } catch (e: IOException) {
                hadNetworkError = true
                Log.w(TAG, "LRCLIB proxy network error: ${e.message}")
            } catch (e: Exception) {
                Log.w(TAG, "LRCLIB proxy parse error: ${e.message}")
            }

            // 2. Quiet fallback: KuGou (RF-friendly synced LRC) if LRCLIB had no match
            if (result.syncedLyricsList == null && result.plainLyrics.isNullOrBlank()) {
                val primaryArtist = artist.split(",", "/").firstOrNull()?.trim().orEmpty().ifBlank { artist }
                try {
                    val kuGouLrc = fetchKuGouLrc(primaryArtist, title, durationSec * 1000L)
                    if (!kuGouLrc.isNullOrBlank()) {
                        val synced = parseLrcToLyricsList(kuGouLrc, song.artist, song.title)
                        result = if (synced != null) LyricsResult(synced, null) else LyricsResult(null, kuGouLrc)
                        hadNetworkError = false
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "KuGou fallback error: ${e.message}")
                }
            }

            if (!hadNetworkError || result.syncedLyricsList != null || !result.plainLyrics.isNullOrBlank()) {
                cache.put(cacheKey, result)
            }

            val callbacks: List<Callback> = synchronized(inFlight) {
                inFlight.remove(cacheKey) ?: emptyList()
            }
            mainHandler.post {
                for (cb in callbacks) {
                    try {
                        cb.onResult(result.syncedLyricsList, result.plainLyrics)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun fetchLrcLibExact(baseUrl: String, title: String, artist: String, album: String, durationSec: Int): LrcLibResponse? {
        val builder = Uri.parse("$baseUrl/get").buildUpon()
            .appendQueryParameter("track_name", title)
        if (artist.isNotBlank()) builder.appendQueryParameter("artist_name", artist)
        if (album.isNotBlank()) builder.appendQueryParameter("album_name", album)
        if (durationSec > 0) builder.appendQueryParameter("duration", durationSec.toString())

        val req = Request.Builder()
            .url(builder.build().toString())
            .header("User-Agent", "SNB13Music/1.0")
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body.string()
            if (body.isBlank()) return null
            return gson.fromJson(body, LrcLibResponse::class.java)
        }
    }

    private fun fetchLrcLibSearch(baseUrl: String, title: String, artist: String): LrcLibResponse? {
        val builder = Uri.parse("$baseUrl/search").buildUpon()
            .appendQueryParameter("track_name", title)
        if (artist.isNotBlank()) builder.appendQueryParameter("artist_name", artist)

        val req = Request.Builder()
            .url(builder.build().toString())
            .header("User-Agent", "SNB13Music/1.0")
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body.string()
            if (body.isBlank()) return null
            val listType = object : TypeToken<List<LrcLibResponse>>() {}.type
            val list: List<LrcLibResponse> = gson.fromJson(body, listType) ?: return null
            return list.firstOrNull { !it.syncedLyrics.isNullOrBlank() }
                ?: list.firstOrNull { !it.plainLyrics.isNullOrBlank() }
        }
    }

    private fun fetchKuGouLrc(artist: String, title: String, durationMs: Long): String? {
        val keyword = if (artist.isNotBlank()) "$artist - $title" else title
        var candidate = searchKuGouCandidate(keyword, durationMs)
        if (candidate == null && durationMs > 0L) {
            candidate = searchKuGouCandidate(keyword, 0L)
        }
        val (id, accessKey) = candidate ?: return null

        val downloadUrl = Uri.parse("https://lyrics.kugou.com/download").buildUpon()
            .appendQueryParameter("ver", "1")
            .appendQueryParameter("client", "pc")
            .appendQueryParameter("id", id)
            .appendQueryParameter("accesskey", accessKey)
            .appendQueryParameter("fmt", "lrc")
            .appendQueryParameter("charset", "utf8")
            .build()
            .toString()

        val req = Request.Builder()
            .url(downloadUrl)
            .header("User-Agent", "Mozilla/5.0")
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body.string()
            if (body.isBlank()) return null
            val root = JsonParser.parseString(body).asJsonObject
            val encoded = root.get("content")?.asString ?: return null
            if (encoded.isBlank()) return null
            val decodedBytes = Base64.decode(encoded, Base64.DEFAULT)
            return String(decodedBytes, Charsets.UTF_8).removePrefix("\uFEFF").trim()
        }
    }

    private fun searchKuGouCandidate(keyword: String, durationMs: Long): Pair<String, String>? {
        val builder = Uri.parse("https://krcs.kugou.com/search").buildUpon()
            .appendQueryParameter("ver", "1")
            .appendQueryParameter("man", "yes")
            .appendQueryParameter("client", "mobi")
            .appendQueryParameter("keyword", keyword)
        if (durationMs > 0L) {
            builder.appendQueryParameter("duration", durationMs.toString())
        }

        val req = Request.Builder()
            .url(builder.build().toString())
            .header("User-Agent", "Mozilla/5.0")
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body.string()
            if (body.isBlank()) return null
            val root = JsonParser.parseString(body).asJsonObject
            val candidates = root.getAsJsonArray("candidates") ?: return null
            if (candidates.size() == 0) return null
            val best = candidates[0].asJsonObject
            val id = best.get("id")?.asString ?: return null
            val accessKey = best.get("accesskey")?.asString ?: return null
            return id to accessKey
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
            val cleaned = rawLine.trim()
            val matcher = LRC_LINE_PATTERN.matcher(cleaned)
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
