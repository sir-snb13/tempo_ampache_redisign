package com.cappielloantonio.tempo.ampache

import android.net.Uri
import android.util.Log
import com.cappielloantonio.tempo.subsonic.SubsonicPreferences
import com.google.gson.GsonBuilder
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class AmpacheSessionManager(private val preferences: SubsonicPreferences) {

    companion object {
        private const val TAG = "AmpacheSessionManager"
        private const val ERROR_CODE_SESSION_EXPIRED = "4701"

        @JvmStatic
        fun buildServerBaseUrl(rawUrl: String?): String {
            if (rawUrl.isNullOrBlank()) return "http://localhost/server/"
            var url = rawUrl.trim()
            if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
                url = "https://$url"
            }
            if (url.endsWith("/json.server.php", ignoreCase = true)) {
                url = url.substring(0, url.length - "/json.server.php".length)
            }
            url = url.trimEnd('/')
            if (!url.endsWith("/server", ignoreCase = true)) {
                url = "$url/server"
            }
            return "$url/"
        }

        @JvmStatic
        fun sha256(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val hashBytes = digest.digest(input.toByteArray(Charsets.UTF_8))
            return hashBytes.joinToString("") { "%02x".format(it) }
        }
    }

    val baseUrl: String = buildServerBaseUrl(preferences.serverUrl)
    val apiService: AmpacheApiService

    @Volatile
    private var authToken: String? = null

    @Volatile
    private var sessionExpireMillis: Long = 0L

    @Volatile
    var apiMajorVersion: Int = 6
        private set

    @Volatile
    var serverVersion: String? = null
        private set

    @Volatile
    var serverName: String? = null
        private set

    init {
        val okHttpBuilder = OkHttpClient.Builder()
            .callTimeout(2, TimeUnit.MINUTES)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "Tempo-Ampache/1.0")
                    .build()
                chain.proceed(req)
            }
        if (com.cappielloantonio.tempo.BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            okHttpBuilder.addInterceptor(logging)
        }
        val okHttp = okHttpBuilder.build()

        val gson = GsonBuilder().setLenient().create()
        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .client(okHttp)
            .build()

        apiService = retrofit.create(AmpacheApiService::class.java)
    }

    @Synchronized
    @Throws(IOException::class)
    fun ensureAuthToken(forceRefresh: Boolean = false, failedToken: String? = null): String {
        val current = authToken
        val now = System.currentTimeMillis()
        if (forceRefresh && failedToken != null && !current.isNullOrBlank() && current != failedToken) {
            return current
        }
        if (!forceRefresh && !current.isNullOrBlank() && (sessionExpireMillis == 0L || now < sessionExpireMillis - 60_000L)) {
            return current
        }

        val username = preferences.username?.trim().orEmpty()
        val rawPassword = preferences.rawPassword?.trim() ?: preferences.authentication?.password?.trim().orEmpty()

        val response = if (username.isEmpty()) {
            // API Key authentication mode
            apiService.handshakeWithApiKey(rawPassword).execute()
        } else {
            // Username + Password SHA-256 handshake (Ampache standard)
            val timestamp = System.currentTimeMillis() / 1000L
            val passwordHash = sha256(rawPassword)
            val passphrase = sha256("$timestamp$passwordHash")
            apiService.handshakeWithPassword(passphrase, username, timestamp).execute()
        }

        if (!response.isSuccessful) {
            throw IOException("Ampache handshake HTTP ${response.code()}")
        }

        val body = response.body() ?: throw IOException("Empty Ampache handshake response")
        if (body.error != null) {
            throw IOException("${body.error?.errorCode ?: "error"} - ${body.error?.errorMessage ?: "Ampache auth failed"}")
        }
        val token = body.auth
        if (token.isNullOrBlank()) {
            throw IOException("Ampache handshake returned empty auth token")
        }

        authToken = token
        updateSessionMetadata(body)
        return token
    }

    fun getCachedAuthToken(): String? {
        return authToken
    }

    @Synchronized
    fun invalidateSession() {
        authToken = null
        sessionExpireMillis = 0L
    }

    fun <T : AmpacheBaseResponse> executeWithRetry(callFactory: (String) -> retrofit2.Call<T>): T {
        var token = ensureAuthToken(false)
        var response = callFactory(token).execute()
        if (!response.isSuccessful) {
            throw IOException("Ampache HTTP ${response.code()}")
        }
        var body = response.body() ?: throw IOException("Empty Ampache response")
        if (body.error?.errorCode == ERROR_CODE_SESSION_EXPIRED) {
            Log.d(TAG, "Ampache session expired (4701), re-authenticating...")
            token = ensureAuthToken(true, failedToken = token)
            response = callFactory(token).execute()
            if (!response.isSuccessful) {
                throw IOException("Ampache HTTP ${response.code()}")
            }
            body = response.body() ?: throw IOException("Empty Ampache response")
        }
        return body
    }

    fun updateSessionMetadata(authDto: AuthDto) {
        authDto.sessionExpire?.let { expireStr ->
            val parsed = parseIso8601Millis(expireStr)
            sessionExpireMillis = parsed ?: (System.currentTimeMillis() + 30 * 60_000L)
        }
        val verStr = authDto.api ?: authDto.version
        if (!verStr.isNullOrBlank()) {
            serverVersion = verStr
            val major = verStr.split(".").firstOrNull()?.toIntOrNull()
            if (major != null) {
                apiMajorVersion = major
            }
        }
        if (!authDto.server.isNullOrBlank()) {
            serverName = authDto.server
        }
    }

    private fun parseIso8601Millis(isoString: String): Long? {
        val patterns = arrayOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val date = sdf.parse(isoString)
                if (date != null) return date.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun buildStreamUrl(songId: String, maxBitrateKbps: Int? = null): String {
        val token = authToken ?: ""
        val builder = Uri.parse("${baseUrl}json.server.php").buildUpon()
            .appendQueryParameter("action", "stream")
            .appendQueryParameter("stats", "0")
            .appendQueryParameter("auth", token)
            .appendQueryParameter("type", "song")
            .appendQueryParameter("id", songId)

        if (maxBitrateKbps != null && maxBitrateKbps > 0 && maxBitrateKbps < 320) {
            builder.appendQueryParameter("bitrate", (maxBitrateKbps * 1000).toString())
        }
        return builder.build().toString()
    }

    fun buildDownloadUrl(songId: String): String {
        val token = authToken ?: ""
        return Uri.parse("${baseUrl}json.server.php").buildUpon()
            .appendQueryParameter("action", "download")
            .appendQueryParameter("auth", token)
            .appendQueryParameter("type", "song")
            .appendQueryParameter("format", "raw")
            .appendQueryParameter("id", songId)
            .build()
            .toString()
    }

    fun buildArtUrl(idOrUrl: String, type: String = "album", size: Int = -1): String {
        if (idOrUrl.startsWith("http://", ignoreCase = true) || idOrUrl.startsWith("https://", ignoreCase = true)) {
            val token = authToken
            if (!token.isNullOrBlank() && idOrUrl.contains("auth=")) {
                return idOrUrl.replace(Regex("auth=[^&]+"), "auth=" + Regex.escapeReplacement(token))
            }
            return idOrUrl
        }
        val token = authToken ?: ""
        val builder = Uri.parse("${baseUrl}json.server.php").buildUpon()
            .appendQueryParameter("action", "get_art")
            .appendQueryParameter("auth", token)
            .appendQueryParameter("type", type)
            .appendQueryParameter("id", idOrUrl)
        if (size > 0) {
            builder.appendQueryParameter("size", "${size}x${size}")
        }
        return builder.build().toString()
    }
}
