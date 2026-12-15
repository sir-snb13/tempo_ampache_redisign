package com.cappielloantonio.tempo.ampache

import androidx.annotation.Keep
import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

@Keep
open class AmpacheBaseResponse {
    @SerializedName("error")
    var error: ErrorDto? = null
}

@Keep
data class ErrorDto(
    @SerializedName("errorAction") val errorAction: String? = null,
    @SerializedName("errorCode") val errorCode: String? = null,
    @SerializedName("errorType") val errorType: String? = null,
    @SerializedName("errorMessage") val errorMessage: String? = null
)

@Keep
class SuccessResponse : AmpacheBaseResponse() {
    @SerializedName("success")
    var success: Any? = null
}

@Keep
class AuthDto : AmpacheBaseResponse() {
    @SerializedName("auth") var auth: String? = null
    @SerializedName("api") var api: String? = null
    @SerializedName("session_expire") var sessionExpire: String? = null
    @SerializedName("update") var update: String? = null
    @SerializedName("add") var add: String? = null
    @SerializedName("clean") var clean: String? = null
    @SerializedName("songs") var songs: Int? = null
    @SerializedName("albums") var albums: Int? = null
    @SerializedName("artists") var artists: Int? = null
    @SerializedName("playlists") var playlists: Int? = null
    @SerializedName("genres") var genres: Int? = null
    @SerializedName("server") var server: String? = null
    @SerializedName("version") var version: String? = null
    @SerializedName("compatible") var compatible: String? = null
    @SerializedName("username") var username: String? = null
}

@Keep
data class MusicAttributeDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null
)

@Keep
class ArtistsResponse : AmpacheBaseResponse() {
    @SerializedName("total_count") var totalCount: Int? = null
    @SerializedName("artist") var artists: List<ArtistDto>? = null
}

@Keep
class ArtistDto : AmpacheBaseResponse() {
    @SerializedName("id") var id: String? = null
    @SerializedName("name") var name: String? = null
    @SerializedName("albums") var albums: List<AlbumDto>? = null
    @SerializedName("albumcount") var albumCount: Any? = null
    @SerializedName("songcount") var songCount: Any? = null
    @SerializedName("art") var art: String? = null
    @SerializedName("has_art") var hasArt: Any? = null
    @SerializedName("flag") var flag: Any? = null
    @SerializedName("summary") var summary: String? = null
    @SerializedName("mbid") var mbid: String? = null
    @SerializedName("genre") var genre: List<MusicAttributeDto>? = null
}

@Keep
class AlbumsResponse : AmpacheBaseResponse() {
    @SerializedName("total_count") var totalCount: Int? = null
    @SerializedName("album") var albums: List<AlbumDto>? = null
}

@Keep
class AlbumDto : AmpacheBaseResponse() {
    @SerializedName("id") var id: String? = null
    @SerializedName("name") var name: String? = null
    @SerializedName("artist") var artist: MusicAttributeDto? = null
    @SerializedName("artists") var artists: List<MusicAttributeDto>? = null
    @SerializedName("time") var time: Any? = null
    @SerializedName("year") var year: Any? = null
    @SerializedName("tracks") var tracks: List<SongDto>? = null
    @SerializedName("songcount") var songCount: Any? = null
    @SerializedName("diskcount") var diskCount: Any? = null
    @SerializedName("art") var art: String? = null
    @SerializedName("has_art") var hasArt: Any? = null
    @SerializedName("flag") var flag: Any? = null
    @SerializedName("rating") var rating: Any? = null
    @SerializedName("averagerating") var averageRating: Any? = null
    @SerializedName(value = "playcount", alternate = ["play_count", "played", "plays"]) var playCount: Any? = null
    @SerializedName("genre") var genre: List<MusicAttributeDto>? = null
    @SerializedName("mbid") var mbid: String? = null
}

@Keep
class SongsResponse : AmpacheBaseResponse() {
    @SerializedName("total_count") var totalCount: Int? = null
    @SerializedName("song") var songs: List<SongDto>? = null
}

@Keep
class SongDto : AmpacheBaseResponse() {
    @SerializedName("id") var id: String? = null
    @SerializedName("title") var title: String? = null
    @SerializedName("name") var name: String? = null
    @SerializedName("artist") var artist: MusicAttributeDto? = null
    @SerializedName("album") var album: MusicAttributeDto? = null
    @SerializedName("albumartist") var albumArtist: MusicAttributeDto? = null
    @SerializedName("genre") var genre: List<MusicAttributeDto>? = null
    @SerializedName("track") var track: Any? = null
    @SerializedName("disk") var disk: Any? = null
    @SerializedName("year") var year: Any? = null
    @SerializedName("time") var time: Any? = null
    @SerializedName("size") var size: Any? = null
    @SerializedName("bitrate") var bitrate: Any? = null
    @SerializedName("stream_bitrate") var streamBitrate: Any? = null
    @SerializedName("mime") var mime: String? = null
    @SerializedName("stream_mime") var streamMime: String? = null
    @SerializedName("format") var format: String? = null
    @SerializedName("stream_format") var streamFormat: String? = null
    @SerializedName("filename") var filename: String? = null
    @SerializedName("url") var url: String? = null
    @SerializedName("art") var art: String? = null
    @SerializedName("has_art") var hasArt: Any? = null
    @SerializedName("flag") var flag: Any? = null
    @SerializedName("rating") var rating: Any? = null
    @SerializedName("averagerating") var averageRating: Any? = null
    @SerializedName(value = "playcount", alternate = ["play_count", "played", "plays"]) var playCount: Any? = null
    @SerializedName("playlisttrack") var playlistTrack: Any? = null
    @SerializedName("lyrics") var lyrics: String? = null
}

@Keep
class PlaylistsResponse : AmpacheBaseResponse() {
    @SerializedName("total_count") var totalCount: Int? = null
    @SerializedName("playlist") var playlists: List<PlaylistDto>? = null
}

@Keep
class PlaylistDto : AmpacheBaseResponse() {
    @SerializedName("id") var id: String? = null
    @SerializedName("name") var name: String? = null
    @SerializedName("owner") var owner: String? = null
    @SerializedName("items") var items: JsonElement? = null
    @SerializedName("type") var type: String? = null
    @SerializedName("art") var art: String? = null
    @SerializedName("has_art") var hasArt: Any? = null
}

@Keep
class GenresResponse : AmpacheBaseResponse() {
    @SerializedName("genre") var genres: List<GenreDto>? = null
    @SerializedName("tag") var tags: List<GenreDto>? = null
}

@Keep
class GenreDto : AmpacheBaseResponse() {
    @SerializedName("id") var id: String? = null
    @SerializedName("name") var name: String? = null
    @SerializedName("albums") var albums: Any? = null
    @SerializedName("artists") var artists: Any? = null
    @SerializedName("songs") var songs: Any? = null
}

@Keep
class PodcastsResponse : AmpacheBaseResponse() {
    @SerializedName("podcast") var podcasts: List<PodcastDto>? = null
}

@Keep
class PodcastDto : AmpacheBaseResponse() {
    @SerializedName("id") var id: String? = null
    @SerializedName("title") var title: String? = null
    @SerializedName("description") var description: String? = null
    @SerializedName("feed") var feed: String? = null
    @SerializedName("art") var art: String? = null
    @SerializedName("has_art") var hasArt: Any? = null
}

@Keep
class PodcastEpisodesResponse : AmpacheBaseResponse() {
    @SerializedName("podcast_episode") var episodes: List<PodcastEpisodeDto>? = null
}

@Keep
class PodcastEpisodeDto : AmpacheBaseResponse() {
    @SerializedName("id") var id: String? = null
    @SerializedName("title") var title: String? = null
    @SerializedName("description") var description: String? = null
    @SerializedName("podcast") var podcast: MusicAttributeDto? = null
    @SerializedName("art") var art: String? = null
    @SerializedName("has_art") var hasArt: Any? = null
    @SerializedName("pubdate") var pubDate: String? = null
    @SerializedName("state") var state: String? = null
    @SerializedName("filesize") var fileSize: Any? = null
    @SerializedName("filelength") var fileLength: Any? = null
    @SerializedName("bitrate") var bitrate: Any? = null
    @SerializedName("mime") var mime: String? = null
}

@Keep
class ShareDto : AmpacheBaseResponse() {
    @SerializedName("id") var id: String? = null
    @SerializedName("public_url") var publicUrl: String? = null
    @SerializedName("description") var description: String? = null
    @SerializedName("owner") var owner: String? = null
}

object AmpacheParseUtils {
    fun toBooleanFlag(value: Any?): Boolean {
        return when (value) {
            is Boolean -> value
            is Number -> value.toInt() != 0
            is String -> value.equals("true", ignoreCase = true) || value == "1"
            else -> false
        }
    }

    fun toIntOrNull(value: Any?): Int? {
        return when (value) {
            is Number -> value.toInt()
            is String -> value.trim().toDoubleOrNull()?.toInt()
            else -> null
        }
    }

    fun toLongOrNull(value: Any?): Long? {
        return when (value) {
            is Number -> value.toLong()
            is String -> value.trim().toDoubleOrNull()?.toLong()
            else -> null
        }
    }

    fun toDoubleOrNull(value: Any?): Double? {
        return when (value) {
            is Number -> value.toDouble()
            is String -> value.trim().toDoubleOrNull()
            else -> null
        }
    }

    fun extractArtUrl(hasArt: Any?, art: String?): String? {
        if (art.isNullOrBlank()) return null
        if (hasArt != null && !toBooleanFlag(hasArt)) return null
        return art
    }

    fun extractPlaylistItemCount(items: JsonElement?): Int {
        if (items == null || items.isJsonNull) return 0
        return try {
            when {
                items.isJsonPrimitive -> items.asInt
                items.isJsonArray -> items.asJsonArray.size()
                else -> 0
            }
        } catch (_: Exception) {
            0
        }
    }
}
