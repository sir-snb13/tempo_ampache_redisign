package com.cappielloantonio.tempo.ampache

import android.util.Log
import com.cappielloantonio.tempo.subsonic.SubsonicPreferences
import com.cappielloantonio.tempo.subsonic.base.ApiResponse
import com.cappielloantonio.tempo.subsonic.models.*
import retrofit2.Call
import java.util.concurrent.ConcurrentHashMap

class AmpacheBackend(preferences: SubsonicPreferences) {

    companion object {
        private const val TAG = "AmpacheBackend"
    }

    val sessionManager = AmpacheSessionManager(preferences)
    private val api: AmpacheApiService get() = sessionManager.apiService

    // Cache genre name -> Ampache genre ID for getSongsByGenre(genreName)
    private val genreNameToId = ConcurrentHashMap<String, String>()

    // Cache artist name -> Ampache artist ID for getTopSongs(artistName)
    private val artistNameToId = ConcurrentHashMap<String, String>()

    private fun call(block: () -> ApiResponse): Call<ApiResponse> {
        return AmpacheCall({
            try {
                block()
            } catch (e: Exception) {
                Log.e(TAG, "Ampache request failed: ${e.message}", e)
                AmpacheMapper.errorResponse(0, e.message ?: "Ampache request error")
            }
        }, sessionManager.baseUrl)
    }

    // region System
    fun ping(): Call<ApiResponse> = call {
        sessionManager.ensureAuthToken(false)
        val authDto = sessionManager.executeWithRetry { api.ping(it) }
        if (authDto.error != null) {
            return@call AmpacheMapper.errorResponse(authDto.error!!)
        }
        sessionManager.updateSessionMetadata(authDto)
        AmpacheMapper.okResponse {
            serverVersion = sessionManager.serverVersion ?: authDto.version ?: "6.0"
            type = sessionManager.serverName ?: "Ampache"
            openSubsonic = false
        }
    }

    fun getLicense(): Call<ApiResponse> = call {
        AmpacheMapper.okResponse {
            license = License().apply { isValid = true }
        }
    }

    fun getOpenSubsonicExtensions(): Call<ApiResponse> = call {
        AmpacheMapper.okResponse {
            openSubsonicExtensions = emptyList()
        }
    }
    // endregion

    // region Browsing
    fun getArtists(): Call<ApiResponse> = call {
        val allArtists = mutableListOf<ArtistDto>()
        var offset = 0
        val pageSize = 200
        var pages = 0
        while (pages < 50) {
            val resp = sessionManager.executeWithRetry { token ->
                api.getArtists(auth = token, offset = offset, limit = pageSize, include = "albums")
            }
            if (resp.error != null) {
                if (allArtists.isEmpty()) return@call AmpacheMapper.errorResponse(resp.error!!)
                break
            }
            val batch = resp.artists.orEmpty()
            allArtists.addAll(batch)
            for (a in batch) {
                if (!a.name.isNullOrBlank() && !a.id.isNullOrBlank()) {
                    artistNameToId[a.name!!.lowercase()] = a.id!!
                }
            }
            if (batch.size < pageSize) break
            offset += batch.size
            pages++
        }
        AmpacheMapper.okResponse {
            artists = AmpacheMapper.toArtistsID3(allArtists)
        }
    }

    fun getArtist(id: String): Call<ApiResponse> = call {
        val artistDto = sessionManager.executeWithRetry { token ->
            api.getArtist(auth = token, artistId = id, include = "albums")
        }
        if (artistDto.error != null) {
            return@call AmpacheMapper.errorResponse(artistDto.error!!)
        }
        val albumsResp = sessionManager.executeWithRetry { token ->
            api.getArtistAlbums(auth = token, artistId = id, offset = 0, limit = 0)
        }
        val albums = albumsResp.albums ?: artistDto.albums.orEmpty()
        if (!artistDto.name.isNullOrBlank() && !artistDto.id.isNullOrBlank()) {
            artistNameToId[artistDto.name!!.lowercase()] = artistDto.id!!
        }
        AmpacheMapper.okResponse {
            artist = AmpacheMapper.toArtistWithAlbumsID3(artistDto, albums)
        }
    }

    fun getArtistInfo2(id: String): Call<ApiResponse> = call {
        val artistDto = sessionManager.executeWithRetry { token ->
            api.getArtist(auth = token, artistId = id, include = "albums")
        }
        val similarResp = try {
            sessionManager.executeWithRetry { token ->
                api.getSimilarArtists(auth = token, artistId = id, limit = 20)
            }
        } catch (_: Exception) {
            null
        }
        val artUrl = AmpacheMapper.resolveArtistCoverArt(artistDto)
        AmpacheMapper.okResponse {
            artistInfo2 = ArtistInfo2().apply {
                biography = artistDto.summary
                musicBrainzId = artistDto.mbid
                smallImageUrl = artUrl
                mediumImageUrl = artUrl
                largeImageUrl = artUrl
                similarArtists = similarResp?.artists.orEmpty().map { AmpacheMapper.toSimilarArtistID3(it) }
            }
        }
    }

    fun getAlbum(id: String): Call<ApiResponse> = call {
        val albumDto = sessionManager.executeWithRetry { token ->
            api.getAlbum(auth = token, albumId = id)
        }
        if (albumDto.error != null) {
            return@call AmpacheMapper.errorResponse(albumDto.error!!)
        }
        val songsResp = sessionManager.executeWithRetry { token ->
            api.getAlbumSongs(auth = token, albumId = id, offset = 0, limit = 0)
        }
        val songs = songsResp.songs ?: albumDto.tracks.orEmpty()
        AmpacheMapper.okResponse {
            album = AmpacheMapper.toAlbumWithSongsID3(albumDto, songs)
        }
    }

    fun getSong(id: String): Call<ApiResponse> = call {
        val songDto = sessionManager.executeWithRetry { token ->
            api.getSong(auth = token, songId = id)
        }
        if (songDto.error != null) {
            return@call AmpacheMapper.errorResponse(songDto.error!!)
        }
        AmpacheMapper.okResponse {
            song = AmpacheMapper.toChild(songDto)
        }
    }

    fun getGenres(): Call<ApiResponse> = call {
        val resp = sessionManager.executeWithRetry { token ->
            if (sessionManager.apiMajorVersion >= 5) {
                api.getGenres(auth = token, offset = 0, limit = 0)
            } else {
                api.getTags(auth = token, offset = 0, limit = 0)
            }
        }
        if (resp.error != null) {
            return@call AmpacheMapper.errorResponse(resp.error!!)
        }
        val list = resp.genres ?: resp.tags.orEmpty()
        for (g in list) {
            if (!g.name.isNullOrBlank() && !g.id.isNullOrBlank()) {
                genreNameToId[g.name!!.lowercase()] = g.id!!
            }
        }
        AmpacheMapper.okResponse {
            genres = Genres().apply {
                this.genres = list.map { AmpacheMapper.toGenre(it) }
            }
        }
    }

    fun getTopSongs(artistName: String, count: Int): Call<ApiResponse> = call {
        val limit = if (count > 0) count else 50
        var artistId = artistNameToId[artistName.lowercase()]
        if (artistId == null) {
            val found = sessionManager.executeWithRetry { token ->
                api.getArtists(auth = token, filter = artistName, exact = 1, limit = 5, include = null)
            }
            artistId = found.artists?.firstOrNull()?.id
            if (artistId != null) {
                artistNameToId[artistName.lowercase()] = artistId
            }
        }
        val songsList = if (artistId != null) {
            val resp = sessionManager.executeWithRetry { token ->
                api.getArtistSongs(auth = token, artistId = artistId, offset = 0, limit = limit, top50 = 1)
            }
            val top = resp.songs.orEmpty()
            if (top.isNotEmpty()) {
                top
            } else {
                sessionManager.executeWithRetry { token ->
                    api.getArtistSongs(auth = token, artistId = artistId, offset = 0, limit = limit, top50 = 0)
                }.songs.orEmpty()
            }
        } else {
            emptyList()
        }
        AmpacheMapper.okResponse {
            topSongs = TopSongs().apply {
                songs = songsList.map { AmpacheMapper.toChild(it) }
            }
        }
    }

    fun getSimilarSongs2(id: String, limit: Int): Call<ApiResponse> = call {
        val count = if (limit > 0) limit else 20
        val songs = mutableListOf<SongDto>()
        try {
            val similarArtists = sessionManager.executeWithRetry { token ->
                api.getSimilarArtists(auth = token, artistId = id, limit = 5)
            }.artists.orEmpty()
            for (sim in similarArtists) {
                val simId = sim.id ?: continue
                val simSongs = sessionManager.executeWithRetry { token ->
                    api.getArtistSongs(auth = token, artistId = simId, offset = 0, limit = 5)
                }.songs.orEmpty()
                songs.addAll(simSongs)
                if (songs.size >= count) break
            }
        } catch (_: Exception) {
        }
        if (songs.isEmpty()) {
            val fallback = sessionManager.executeWithRetry { token ->
                api.getSongStats(auth = token, filter = "random", limit = count)
            }.songs.orEmpty()
            songs.addAll(fallback)
        }
        AmpacheMapper.okResponse {
            similarSongs2 = SimilarSongs2().apply {
                this.songs = songs.take(count).map { AmpacheMapper.toChild(it) }
            }
        }
    }

    fun getSimilarSongs(id: String, count: Int): Call<ApiResponse> = call {
        val limit = if (count > 0) count else 20
        val randomSongs = sessionManager.executeWithRetry { token ->
            api.getSongStats(auth = token, filter = "random", limit = limit)
        }.songs.orEmpty()
        AmpacheMapper.okResponse {
            similarSongs = SimilarSongs().apply {
                songs = randomSongs.map { AmpacheMapper.toChild(it) }
            }
        }
    }
    // endregion

    // region AlbumSongList
    fun getAlbumList2(type: String?, size: Int, offset: Int, fromYear: Int?, toYear: Int?): Call<ApiResponse> = call {
        val limit = if (size > 0) size else 50
        val resp: AlbumsResponse = when (type) {
            "newest" -> sessionManager.executeWithRetry { token ->
                api.getAlbumStats(auth = token, filter = "newest", offset = offset, limit = limit)
            }
            "recent" -> sessionManager.executeWithRetry { token ->
                api.getAlbumStats(auth = token, filter = "recent", offset = offset, limit = limit)
            }
            "frequent" -> sessionManager.executeWithRetry { token ->
                api.getAlbumStats(auth = token, filter = "frequent", offset = offset, limit = limit)
            }
            "random" -> sessionManager.executeWithRetry { token ->
                api.getAlbumStats(auth = token, filter = "random", offset = offset, limit = limit)
            }
            "starred" -> sessionManager.executeWithRetry { token ->
                api.getAlbumStats(auth = token, filter = "flagged", offset = offset, limit = limit)
            }
            "highest" -> sessionManager.executeWithRetry { token ->
                api.getAlbumStats(auth = token, filter = "highest", offset = offset, limit = limit)
            }
            "alphabeticalByArtist" -> sessionManager.executeWithRetry { token ->
                api.getAlbums(auth = token, sort = "artist,ASC", offset = offset, limit = limit)
            }
            "byYear" -> sessionManager.executeWithRetry { token ->
                val sortOrder = if (fromYear != null && toYear != null && fromYear > toYear) "year,DESC" else "year,ASC"
                api.getAlbums(auth = token, sort = sortOrder, offset = offset, limit = limit)
            }
            else -> sessionManager.executeWithRetry { token ->
                api.getAlbums(auth = token, sort = "name,ASC", offset = offset, limit = limit)
            }
        }
        if (resp.error != null) {
            return@call AmpacheMapper.errorResponse(resp.error!!)
        }
        var albums = resp.albums.orEmpty().map { AmpacheMapper.toAlbumID3(it) }
        if (type == "byYear" && fromYear != null && toYear != null) {
            val minY = minOf(fromYear, toYear)
            val maxY = maxOf(fromYear, toYear)
            val filtered = albums.filter { it.year in minY..maxY }
            if (filtered.isNotEmpty()) albums = filtered
        }
        AmpacheMapper.okResponse {
            albumList2 = AlbumList2().apply {
                this.albums = albums
            }
        }
    }

    fun getRandomSongs(size: Int, fromYear: Int?, toYear: Int?): Call<ApiResponse> = call {
        val limit = if (size > 0) size else 50
        val resp = sessionManager.executeWithRetry { token ->
            api.getSongStats(auth = token, filter = "random", limit = limit)
        }
        var songDtos = resp.songs.orEmpty()
        if (songDtos.isEmpty()) {
            songDtos = try {
                sessionManager.executeWithRetry { token ->
                    api.searchSongs(auth = token, filter = "", limit = limit)
                }.songs.orEmpty().shuffled()
            } catch (_: Exception) {
                emptyList()
            }
        }
        AmpacheMapper.okResponse {
            randomSongs = Songs().apply {
                songs = songDtos.map { AmpacheMapper.toChild(it) }
            }
        }
    }

    fun getMostPlayedSongs(count: Int): Call<ApiResponse> = call {
        val limit = if (count > 0) count else 25
        var songDtos = try {
            sessionManager.executeWithRetry { token ->
                api.getSongStats(auth = token, type = "song", filter = "frequent", limit = limit)
            }.songs.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        if (songDtos.isEmpty()) {
            songDtos = try {
                sessionManager.executeWithRetry { token ->
                    api.getSongStats(auth = token, type = "song", filter = "popular", limit = limit)
                }.songs.orEmpty()
            } catch (_: Exception) {
                emptyList()
            }
        }
        val mapped = songDtos
            .map { AmpacheMapper.toChild(it) }
            .sortedByDescending { it.playCount ?: 0L }
        AmpacheMapper.okResponse {
            randomSongs = Songs().apply {
                songs = mapped
            }
        }
    }

    fun getSongsByGenre(genreName: String, count: Int, offset: Int): Call<ApiResponse> = call {
        val limit = if (count > 0) count else 50
        var genreId = genreNameToId[genreName.lowercase()]
        if (genreId == null) {
            val gResp = sessionManager.executeWithRetry { token ->
                if (sessionManager.apiMajorVersion >= 5) {
                    api.getGenres(auth = token, filter = genreName, limit = 10)
                } else {
                    api.getTags(auth = token, filter = genreName, limit = 10)
                }
            }
            val found = (gResp.genres ?: gResp.tags.orEmpty()).firstOrNull {
                it.name.equals(genreName, ignoreCase = true)
            } ?: (gResp.genres ?: gResp.tags.orEmpty()).firstOrNull()
            genreId = found?.id
            if (genreId != null) {
                genreNameToId[genreName.lowercase()] = genreId
            }
        }
        val songsList = if (genreId != null) {
            sessionManager.executeWithRetry { token ->
                api.getGenreSongs(auth = token, genreId = genreId, offset = offset, limit = limit)
            }.songs.orEmpty()
        } else {
            emptyList()
        }
        AmpacheMapper.okResponse {
            songsByGenre = Songs().apply {
                songs = songsList.map { AmpacheMapper.toChild(it) }
            }
        }
    }

    fun getStarred2(): Call<ApiResponse> = call {
        val flaggedSongs = try {
            sessionManager.executeWithRetry { token ->
                api.getSongStats(auth = token, filter = "flagged", limit = 200)
            }.songs.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        val flaggedAlbums = try {
            sessionManager.executeWithRetry { token ->
                api.getAlbumStats(auth = token, filter = "flagged", limit = 200)
            }.albums.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        val flaggedArtists = try {
            sessionManager.executeWithRetry { token ->
                api.getArtistStats(auth = token, filter = "flagged", limit = 200)
            }.artists.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        AmpacheMapper.okResponse {
            starred2 = Starred2().apply {
                songs = flaggedSongs.map { AmpacheMapper.toChild(it) }
                albums = flaggedAlbums.map { AmpacheMapper.toAlbumID3(it) }
                artists = flaggedArtists.map { AmpacheMapper.toArtistID3(it) }
            }
        }
    }
    // endregion

    // region Playlists
    fun getPlaylists(): Call<ApiResponse> = call {
        val resp = sessionManager.executeWithRetry { token ->
            api.getPlaylists(auth = token, offset = 0, limit = 0)
        }
        if (resp.error != null) {
            return@call AmpacheMapper.errorResponse(resp.error!!)
        }
        AmpacheMapper.okResponse {
            playlists = Playlists(resp.playlists.orEmpty().map { AmpacheMapper.toPlaylist(it) })
        }
    }

    fun getPlaylist(id: String): Call<ApiResponse> = call {
        val dto = sessionManager.executeWithRetry { token ->
            api.getPlaylist(auth = token, playlistId = id)
        }
        if (dto.error != null) {
            return@call AmpacheMapper.errorResponse(dto.error!!)
        }
        val songsResp = sessionManager.executeWithRetry { token ->
            api.getPlaylistSongs(auth = token, playlistId = id, offset = 0, limit = 0)
        }
        AmpacheMapper.okResponse {
            playlist = AmpacheMapper.toPlaylistWithSongs(dto, songsResp.songs.orEmpty())
        }
    }

    fun createPlaylist(playlistId: String?, name: String?, songsId: ArrayList<String>?): Call<ApiResponse> = call {
        var targetId = playlistId
        var createdDto: PlaylistDto? = null
        if (targetId.isNullOrBlank()) {
            createdDto = sessionManager.executeWithRetry { token ->
                api.createPlaylist(auth = token, name = name ?: "Playlist", type = "private")
            }
            if (createdDto.error != null) {
                return@call AmpacheMapper.errorResponse(createdDto.error!!)
            }
            targetId = createdDto.id
        }
        if (!targetId.isNullOrBlank() && !songsId.isNullOrEmpty()) {
            for (songId in songsId) {
                try {
                    sessionManager.executeWithRetry { token ->
                        api.addSongToPlaylist(auth = token, playlistId = targetId, songId = songId)
                    }
                } catch (_: Exception) {
                }
            }
        }
        val finalDto = createdDto ?: PlaylistDto().apply {
            id = targetId
            this.name = name
        }
        AmpacheMapper.okResponse {
            playlist = AmpacheMapper.toPlaylistWithSongs(finalDto, emptyList())
        }
    }

    fun updatePlaylist(
        playlistId: String,
        name: String?,
        isPublic: Boolean,
        songIdToAdd: ArrayList<String>?,
        songIndexToRemove: ArrayList<Int>?
    ): Call<ApiResponse> = call {
        if (!name.isNullOrBlank()) {
            val editResp = sessionManager.executeWithRetry { token ->
                api.editPlaylist(
                    auth = token,
                    playlistId = playlistId,
                    name = name,
                    type = if (isPublic) "public" else "private"
                )
            }
            if (editResp.error != null) {
                return@call AmpacheMapper.errorResponse(editResp.error!!)
            }
        }
        if (!songIndexToRemove.isNullOrEmpty()) {
            val currentSongs = sessionManager.executeWithRetry { token ->
                api.getPlaylistSongs(auth = token, playlistId = playlistId, offset = 0, limit = 0)
            }.songs.orEmpty()
            val toRemoveIds = songIndexToRemove.mapNotNull { idx ->
                currentSongs.getOrNull(idx)?.id
            }
            for (songId in toRemoveIds) {
                val removeResp = sessionManager.executeWithRetry { token ->
                    api.removeSongFromPlaylist(auth = token, playlistId = playlistId, songId = songId)
                }
                if (removeResp.error != null) {
                    return@call AmpacheMapper.errorResponse(removeResp.error!!)
                }
            }
        }
        if (!songIdToAdd.isNullOrEmpty()) {
            for (songId in songIdToAdd) {
                val addResp = sessionManager.executeWithRetry { token ->
                    api.addSongToPlaylist(auth = token, playlistId = playlistId, songId = songId)
                }
                if (addResp.error != null) {
                    return@call AmpacheMapper.errorResponse(addResp.error!!)
                }
            }
        }
        AmpacheMapper.okResponse()
    }

    fun deletePlaylist(id: String): Call<ApiResponse> = call {
        val resp = sessionManager.executeWithRetry { token ->
            api.deletePlaylist(auth = token, playlistId = id)
        }
        if (resp.error != null) {
            return@call AmpacheMapper.errorResponse(resp.error!!)
        }
        AmpacheMapper.okResponse()
    }
    // endregion

    // region Searching
    fun search3(query: String, songCount: Int, albumCount: Int, artistCount: Int): Call<ApiResponse> = call {
        val songs = if (songCount > 0) {
            try {
                sessionManager.executeWithRetry { token ->
                    api.searchSongs(auth = token, filter = query, limit = songCount)
                }.songs.orEmpty().map { AmpacheMapper.toChild(it) }
            } catch (_: Exception) {
                emptyList()
            }
        } else emptyList()

        val albums = if (albumCount > 0) {
            try {
                sessionManager.executeWithRetry { token ->
                    api.getAlbums(auth = token, filter = query, limit = albumCount)
                }.albums.orEmpty().map { AmpacheMapper.toAlbumID3(it) }
            } catch (_: Exception) {
                emptyList()
            }
        } else emptyList()

        val artists = if (artistCount > 0) {
            try {
                sessionManager.executeWithRetry { token ->
                    api.getArtists(auth = token, filter = query, limit = artistCount, include = "albums")
                }.artists.orEmpty().map { AmpacheMapper.toArtistID3(it) }
            } catch (_: Exception) {
                emptyList()
            }
        } else emptyList()

        AmpacheMapper.okResponse {
            searchResult3 = SearchResult3().apply {
                this.songs = songs
                this.albums = albums
                this.artists = artists
            }
        }
    }
    // endregion

    // region MediaAnnotation
    fun star(id: String?, albumId: String?, artistId: String?, flagValue: Int): Call<ApiResponse> = call {
        if (!id.isNullOrBlank()) {
            val resp = sessionManager.executeWithRetry { token ->
                api.flag(auth = token, type = "song", id = id, flag = flagValue)
            }
            if (resp.error != null) return@call AmpacheMapper.errorResponse(resp.error!!)
        }
        if (!albumId.isNullOrBlank()) {
            val resp = sessionManager.executeWithRetry { token ->
                api.flag(auth = token, type = "album", id = albumId, flag = flagValue)
            }
            if (resp.error != null) return@call AmpacheMapper.errorResponse(resp.error!!)
        }
        if (!artistId.isNullOrBlank()) {
            val resp = sessionManager.executeWithRetry { token ->
                api.flag(auth = token, type = "artist", id = artistId, flag = flagValue)
            }
            if (resp.error != null) return@call AmpacheMapper.errorResponse(resp.error!!)
        }
        AmpacheMapper.okResponse()
    }

    fun setRating(id: String, rating: Int): Call<ApiResponse> = call {
        val resp = sessionManager.executeWithRetry { token ->
            api.rate(auth = token, type = "song", id = id, rating = rating)
        }
        if (resp.error != null) return@call AmpacheMapper.errorResponse(resp.error!!)
        AmpacheMapper.okResponse()
    }

    @JvmOverloads
    fun scrobble(id: String, submission: Boolean, playedAtMs: Long? = null): Call<ApiResponse> = call {
        if (submission) {
            val playSeconds = (playedAtMs ?: System.currentTimeMillis()) / 1000L
            val resp = sessionManager.executeWithRetry { token ->
                api.recordPlay(auth = token, songId = id, date = playSeconds)
            }
            if (resp.error != null) return@call AmpacheMapper.errorResponse(resp.error!!)
        }
        AmpacheMapper.okResponse()
    }
    // endregion

    // region Lyrics
    fun getLyricsBySongId(id: String): Call<ApiResponse> = call {
        val songDto = sessionManager.executeWithRetry { token ->
            api.getSong(auth = token, songId = id)
        }
        AmpacheMapper.okResponse {
            lyrics = Lyrics().apply {
                artist = songDto.artist?.name
                title = songDto.title ?: songDto.name
                value = songDto.lyrics ?: ""
            }
        }
    }

    fun getLyrics(artist: String?, title: String?): Call<ApiResponse> = call {
        val query = title ?: artist ?: ""
        val songDto = if (query.isNotBlank()) {
            sessionManager.executeWithRetry { token ->
                api.searchSongs(auth = token, filter = query, limit = 5)
            }.songs.orEmpty().firstOrNull { !it.lyrics.isNullOrBlank() }
        } else null
        AmpacheMapper.okResponse {
            lyrics = Lyrics().apply {
                this.artist = artist
                this.title = title
                value = songDto?.lyrics ?: ""
            }
        }
    }
    // endregion

    // region Podcasts
    fun getPodcasts(includeEpisodes: Boolean, channelId: String?): Call<ApiResponse> = call {
        val resp = sessionManager.executeWithRetry { token ->
            api.getPodcasts(auth = token)
        }
        val channels = resp.podcasts.orEmpty()
            .filter { channelId.isNullOrBlank() || it.id == channelId }
            .map { podcast ->
                val episodes = if (includeEpisodes && !podcast.id.isNullOrBlank()) {
                    try {
                        sessionManager.executeWithRetry { token ->
                            api.getPodcastEpisodes(auth = token, podcastId = podcast.id!!, limit = 50)
                        }.episodes
                    } catch (_: Exception) {
                        null
                    }
                } else null
                AmpacheMapper.toPodcastChannel(podcast, episodes)
            }
        AmpacheMapper.okResponse {
            podcasts = Podcasts().apply {
                this.channels = channels
            }
        }
    }

    fun getNewestPodcasts(count: Int): Call<ApiResponse> = call {
        val resp = sessionManager.executeWithRetry { token ->
            api.getPodcasts(auth = token)
        }
        val allEpisodes = mutableListOf<PodcastEpisode>()
        for (podcast in resp.podcasts.orEmpty().take(5)) {
            val pid = podcast.id ?: continue
            val eps = try {
                sessionManager.executeWithRetry { token ->
                    api.getPodcastEpisodes(auth = token, podcastId = pid, limit = 10)
                }.episodes.orEmpty()
            } catch (_: Exception) {
                emptyList()
            }
            allEpisodes.addAll(eps.map { AmpacheMapper.toPodcastEpisode(it, pid) })
            if (allEpisodes.size >= count) break
        }
        AmpacheMapper.okResponse {
            newestPodcasts = NewestPodcasts().apply {
                episodes = allEpisodes.take(if (count > 0) count else 20)
            }
        }
    }
    // endregion

    // region Sharing
    fun createShare(id: String, description: String?): Call<ApiResponse> = call {
        val shareDto = sessionManager.executeWithRetry { token ->
            api.createShare(auth = token, id = id, type = "song", description = description)
        }
        if (shareDto.error != null) {
            return@call AmpacheMapper.errorResponse(shareDto.error!!)
        }
        AmpacheMapper.okResponse {
            shares = Shares().apply {
                shares = listOf(AmpacheMapper.toShare(shareDto))
            }
        }
    }
    // endregion

    // region Graceful empty responses for Subsonic-only endpoints
    fun emptyOk(): Call<ApiResponse> = call {
        AmpacheMapper.okResponse()
    }
    // endregion
}
