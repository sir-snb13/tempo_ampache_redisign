package com.cappielloantonio.tempo.ampache

import com.cappielloantonio.tempo.subsonic.base.ApiResponse
import com.cappielloantonio.tempo.subsonic.models.*
import java.util.Date

object AmpacheMapper {

    fun okResponse(block: SubsonicResponse.() -> Unit = {}): ApiResponse {
        val resp = SubsonicResponse().apply {
            status = ResponseStatus.OK
            version = "1.15.0"
            type = "Ampache"
            block()
        }
        return ApiResponse().apply {
            subsonicResponse = resp
        }
    }

    fun errorResponse(code: Int, message: String?): ApiResponse {
        val err = Error().apply {
            this.code = code
            this.message = message ?: "Ampache API error"
        }
        val resp = SubsonicResponse().apply {
            status = ResponseStatus.FAILED
            version = "1.15.0"
            type = "Ampache"
            error = err
        }
        return ApiResponse().apply {
            subsonicResponse = resp
        }
    }

    fun errorResponse(errorDto: ErrorDto): ApiResponse {
        val codeInt = errorDto.errorCode?.toIntOrNull() ?: 0
        return errorResponse(codeInt, errorDto.errorMessage)
    }

    fun resolveArtistCoverArt(dto: ArtistDto, extraAlbums: List<AlbumDto>? = null): String? {
        val directArt = AmpacheParseUtils.extractArtUrl(dto.hasArt, dto.art)
        if (!directArt.isNullOrBlank()) {
            return directArt
        }
        // Fallback: pull cover art from the artist's albums
        val albumSources = dto.albums ?: extraAlbums
        if (!albumSources.isNullOrEmpty()) {
            for (album in albumSources) {
                val albumArt = AmpacheParseUtils.extractArtUrl(album.hasArt, album.art)
                if (!albumArt.isNullOrBlank()) {
                    return albumArt
                }
            }
        }
        return null
    }

    fun toArtistID3(dto: ArtistDto, extraAlbums: List<AlbumDto>? = null): ArtistID3 {
        return ArtistID3().apply {
            id = dto.id
            name = dto.name ?: ""
            coverArtId = resolveArtistCoverArt(dto, extraAlbums)
            albumCount = AmpacheParseUtils.toIntOrNull(dto.albumCount) ?: (dto.albums?.size ?: extraAlbums?.size ?: 0)
            songCount = AmpacheParseUtils.toIntOrNull(dto.songCount) ?: -1
            starred = if (AmpacheParseUtils.toBooleanFlag(dto.flag)) Date() else null
        }
    }

    fun toSimilarArtistID3(dto: ArtistDto): SimilarArtistID3 {
        return SimilarArtistID3().apply {
            id = dto.id
            name = dto.name ?: ""
            coverArtId = resolveArtistCoverArt(dto)
            albumCount = AmpacheParseUtils.toIntOrNull(dto.albumCount) ?: (dto.albums?.size ?: 0)
            starred = if (AmpacheParseUtils.toBooleanFlag(dto.flag)) Date() else null
        }
    }

    fun toArtistWithAlbumsID3(dto: ArtistDto, albums: List<AlbumDto>): ArtistWithAlbumsID3 {
        return ArtistWithAlbumsID3().apply {
            id = dto.id
            name = dto.name ?: ""
            coverArtId = resolveArtistCoverArt(dto, albums)
            albumCount = albums.size.takeIf { it > 0 } ?: (AmpacheParseUtils.toIntOrNull(dto.albumCount) ?: 0)
            starred = if (AmpacheParseUtils.toBooleanFlag(dto.flag)) Date() else null
            this.albums = albums.map { toAlbumID3(it) }
        }
    }

    fun toArtistsID3(artists: List<ArtistDto>): ArtistsID3 {
        val grouped = artists
            .map { toArtistID3(it) }
            .sortedBy { (it.name ?: "").lowercase() }
            .groupBy { artist ->
                val first = artist.name?.trim()?.firstOrNull()?.uppercaseChar()
                if (first != null && first in 'A'..'Z') first.toString()
                else if (first != null && first.isLetter()) first.toString()
                else "#"
            }

        val indices = grouped.entries.sortedBy { it.key }.map { (letter, list) ->
            IndexID3().apply {
                name = letter
                this.artists = list
            }
        }

        return ArtistsID3().apply {
            this.indices = indices
            ignoredArticles = "The El La Los Las Le Les"
        }
    }

    fun toAlbumID3(dto: AlbumDto): AlbumID3 {
        return AlbumID3().apply {
            id = dto.id
            name = dto.name ?: ""
            artist = dto.artist?.name ?: dto.artists?.firstOrNull()?.name ?: ""
            artistId = dto.artist?.id ?: dto.artists?.firstOrNull()?.id
            coverArtId = AmpacheParseUtils.extractArtUrl(dto.hasArt, dto.art)
            songCount = AmpacheParseUtils.toIntOrNull(dto.songCount) ?: (dto.tracks?.size ?: 0)
            duration = AmpacheParseUtils.toIntOrNull(dto.time) ?: 0
            year = AmpacheParseUtils.toIntOrNull(dto.year) ?: 0
            created = Date(0L)
            genre = dto.genre?.firstOrNull()?.name
            starred = if (AmpacheParseUtils.toBooleanFlag(dto.flag)) Date() else null
            userRating = AmpacheParseUtils.toIntOrNull(dto.rating) ?: 0
            val directPlays = AmpacheParseUtils.toLongOrNull(dto.playCount) ?: 0L
            val tracksPlays = dto.tracks?.sumOf { AmpacheParseUtils.toLongOrNull(it.playCount) ?: 0L } ?: 0L
            playCount = if (directPlays > 0L) directPlays else tracksPlays
            musicBrainzId = dto.mbid
            genres = dto.genre?.mapNotNull { g ->
                g.name?.let { ItemGenre().apply { name = it } }
            }
        }
    }

    fun toAlbumWithSongsID3(dto: AlbumDto, songs: List<SongDto>): AlbumWithSongsID3 {
        return AlbumWithSongsID3().apply {
            id = dto.id
            name = dto.name ?: ""
            artist = dto.artist?.name ?: dto.artists?.firstOrNull()?.name ?: ""
            artistId = dto.artist?.id ?: dto.artists?.firstOrNull()?.id
            coverArtId = AmpacheParseUtils.extractArtUrl(dto.hasArt, dto.art)
            songCount = songs.size.takeIf { it > 0 } ?: (AmpacheParseUtils.toIntOrNull(dto.songCount) ?: 0)
            duration = AmpacheParseUtils.toIntOrNull(dto.time)
                ?: songs.sumOf { AmpacheParseUtils.toIntOrNull(it.time) ?: 0 }
            year = AmpacheParseUtils.toIntOrNull(dto.year) ?: 0
            created = Date(0L)
            genre = dto.genre?.firstOrNull()?.name
            starred = if (AmpacheParseUtils.toBooleanFlag(dto.flag)) Date() else null
            userRating = AmpacheParseUtils.toIntOrNull(dto.rating) ?: 0
            val directPlays = AmpacheParseUtils.toLongOrNull(dto.playCount) ?: 0L
            val tracksPlays = songs.sumOf { AmpacheParseUtils.toLongOrNull(it.playCount) ?: 0L }
            playCount = if (directPlays > 0L) directPlays else tracksPlays
            musicBrainzId = dto.mbid
            this.songs = songs.map { toChild(it) }
        }
    }

    fun toChild(dto: SongDto): Child {
        val rawBitrate = AmpacheParseUtils.toIntOrNull(dto.bitrate)
        // Ampache often returns bitrate in bps (e.g. 320000); Tempo expects kbps (e.g. 320)
        val normalizedBitrate = if (rawBitrate != null && rawBitrate > 10000) rawBitrate / 1000 else rawBitrate
        val rawFormat = dto.format ?: dto.streamFormat ?: dto.filename?.substringAfterLast('.', "")
        val suffixVal = rawFormat?.lowercase()?.takeIf { it.isNotBlank() && it.length <= 6 }

        return Child(
            id = dto.id ?: "",
            parentId = dto.album?.id,
            isDir = false,
            title = dto.title ?: dto.name ?: "",
            album = dto.album?.name ?: "",
            artist = dto.artist?.name ?: dto.albumArtist?.name ?: "",
            track = AmpacheParseUtils.toIntOrNull(dto.track),
            year = AmpacheParseUtils.toIntOrNull(dto.year),
            genre = dto.genre?.firstOrNull()?.name,
            coverArtId = AmpacheParseUtils.extractArtUrl(dto.hasArt, dto.art),
            size = AmpacheParseUtils.toLongOrNull(dto.size),
            contentType = dto.mime ?: dto.streamMime ?: "audio/mpeg",
            suffix = suffixVal ?: "mp3",
            transcodedContentType = dto.streamMime,
            transcodedSuffix = dto.streamFormat,
            duration = AmpacheParseUtils.toIntOrNull(dto.time) ?: 0,
            bitrate = normalizedBitrate,
            path = dto.filename,
            isVideo = false,
            userRating = AmpacheParseUtils.toIntOrNull(dto.rating),
            averageRating = AmpacheParseUtils.toDoubleOrNull(dto.averageRating),
            playCount = AmpacheParseUtils.toLongOrNull(dto.playCount),
            discNumber = AmpacheParseUtils.toIntOrNull(dto.disk),
            created = null,
            starred = if (AmpacheParseUtils.toBooleanFlag(dto.flag)) Date() else null,
            albumId = dto.album?.id,
            artistId = dto.artist?.id ?: dto.albumArtist?.id,
            type = "music"
        )
    }

    fun toPlaylist(dto: PlaylistDto): Playlist {
        return Playlist(dto.id ?: "").apply {
            name = dto.name ?: ""
            owner = dto.owner
            isUniversal = dto.type.equals("public", ignoreCase = true)
            songCount = AmpacheParseUtils.extractPlaylistItemCount(dto.items)
            coverArtId = AmpacheParseUtils.extractArtUrl(dto.hasArt, dto.art)
        }
    }

    fun toPlaylistWithSongs(dto: PlaylistDto, songs: List<SongDto>): PlaylistWithSongs {
        val mappedSongs = songs.map { toChild(it) }
        return PlaylistWithSongs(dto.id ?: "").apply {
            name = dto.name ?: ""
            owner = dto.owner
            isUniversal = dto.type.equals("public", ignoreCase = true)
            songCount = mappedSongs.size
            duration = mappedSongs.sumOf { (it.duration ?: 0).toLong() }
            coverArtId = AmpacheParseUtils.extractArtUrl(dto.hasArt, dto.art)
                ?: mappedSongs.firstOrNull { !it.coverArtId.isNullOrBlank() }?.coverArtId
            entries = mappedSongs
        }
    }

    fun toGenre(dto: GenreDto): Genre {
        return Genre().apply {
            genre = dto.name ?: ""
            songCount = AmpacheParseUtils.toIntOrNull(dto.songs) ?: 0
            albumCount = AmpacheParseUtils.toIntOrNull(dto.albums) ?: 0
        }
    }

    fun toPodcastChannel(dto: PodcastDto, episodes: List<PodcastEpisodeDto>? = null): PodcastChannel {
        return PodcastChannel().apply {
            id = dto.id
            title = dto.title ?: ""
            description = dto.description
            url = dto.feed
            coverArtId = AmpacheParseUtils.extractArtUrl(dto.hasArt, dto.art)
            originalImageUrl = coverArtId
            status = "completed"
            this.episodes = episodes?.map { toPodcastEpisode(it, dto.id) }
        }
    }

    fun toPodcastEpisode(dto: PodcastEpisodeDto, channelIdOverride: String? = null): PodcastEpisode {
        return PodcastEpisode().apply {
            id = dto.id
            streamId = dto.id
            channelId = channelIdOverride ?: dto.podcast?.id
            title = dto.title ?: ""
            description = dto.description
            album = dto.podcast?.name
            coverArtId = AmpacheParseUtils.extractArtUrl(dto.hasArt, dto.art)
            size = AmpacheParseUtils.toLongOrNull(dto.fileSize)
            duration = AmpacheParseUtils.toIntOrNull(dto.fileLength) ?: 0
            bitrate = AmpacheParseUtils.toIntOrNull(dto.bitrate)
            contentType = dto.mime ?: "audio/mpeg"
            status = if (dto.state.equals("completed", ignoreCase = true) || dto.state.isNullOrBlank()) "completed" else dto.state
            type = "podcast"
        }
    }

    fun toShare(dto: ShareDto): Share {
        return Share().apply {
            id = dto.id
            url = dto.publicUrl
            description = dto.description
            username = dto.owner
        }
    }
}
