package com.cappielloantonio.tempo.ampache

import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Query

interface AmpacheApiService {

    @GET("json.server.php?action=handshake")
    fun handshakeWithPassword(
        @Query("auth") authHash: String,
        @Query("user") username: String,
        @Query("timestamp") timestamp: Long
    ): Call<AuthDto>

    @GET("json.server.php?action=handshake")
    fun handshakeWithApiKey(
        @Query("auth") apiKey: String
    ): Call<AuthDto>

    @GET("json.server.php?action=ping")
    fun ping(
        @Query("auth") auth: String
    ): Call<AuthDto>

    @GET("json.server.php?action=artists")
    fun getArtists(
        @Query("auth") auth: String,
        @Query("filter") filter: String? = null,
        @Query("exact") exact: Int = 0,
        @Query("album_artist") albumArtist: Int = 0,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 0,
        @Query("include") include: String? = "albums"
    ): Call<ArtistsResponse>

    @GET("json.server.php?action=artist")
    fun getArtist(
        @Query("auth") auth: String,
        @Query("filter") artistId: String,
        @Query("include") include: String? = "albums"
    ): Call<ArtistDto>

    @GET("json.server.php?action=artist_albums")
    fun getArtistAlbums(
        @Query("auth") auth: String,
        @Query("filter") artistId: String,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 0
    ): Call<AlbumsResponse>

    @GET("json.server.php?action=artist_songs")
    fun getArtistSongs(
        @Query("auth") auth: String,
        @Query("filter") artistId: String,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 0,
        @Query("top50") top50: Int = 0
    ): Call<SongsResponse>

    @GET("json.server.php?action=get_similar")
    fun getSimilarArtists(
        @Query("auth") auth: String,
        @Query("filter") artistId: String,
        @Query("type") type: String = "artist",
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 20
    ): Call<ArtistsResponse>

    @GET("json.server.php?action=albums")
    fun getAlbums(
        @Query("auth") auth: String,
        @Query("filter") filter: String? = null,
        @Query("exact") exact: Int = 0,
        @Query("sort") sort: String? = null,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 50
    ): Call<AlbumsResponse>

    @GET("json.server.php?action=album")
    fun getAlbum(
        @Query("auth") auth: String,
        @Query("filter") albumId: String
    ): Call<AlbumDto>

    @GET("json.server.php?action=album_songs")
    fun getAlbumSongs(
        @Query("auth") auth: String,
        @Query("filter") albumId: String,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 0
    ): Call<SongsResponse>

    @GET("json.server.php?action=search_songs")
    fun searchSongs(
        @Query("auth") auth: String,
        @Query("filter") filter: String? = null,
        @Query("exact") exact: Int = 0,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 50
    ): Call<SongsResponse>

    @GET("json.server.php?action=song")
    fun getSong(
        @Query("auth") auth: String,
        @Query("filter") songId: String
    ): Call<SongDto>

    @GET("json.server.php?action=stats")
    fun getAlbumStats(
        @Query("auth") auth: String,
        @Query("type") type: String = "album",
        @Query("filter") filter: String,
        @Query("username") username: String? = null,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 50
    ): Call<AlbumsResponse>

    @GET("json.server.php?action=stats")
    fun getSongStats(
        @Query("auth") auth: String,
        @Query("type") type: String = "song",
        @Query("filter") filter: String,
        @Query("username") username: String? = null,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 50
    ): Call<SongsResponse>

    @GET("json.server.php?action=stats")
    fun getArtistStats(
        @Query("auth") auth: String,
        @Query("type") type: String = "artist",
        @Query("filter") filter: String,
        @Query("username") username: String? = null,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 50
    ): Call<ArtistsResponse>

    @GET("json.server.php?action=playlists")
    fun getPlaylists(
        @Query("auth") auth: String,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 0,
        @Query("hide_search") hideSearch: Int = 0,
        @Query("show_dupes") showDupes: Int = 1
    ): Call<PlaylistsResponse>

    @GET("json.server.php?action=playlist")
    fun getPlaylist(
        @Query("auth") auth: String,
        @Query("filter") playlistId: String
    ): Call<PlaylistDto>

    @GET("json.server.php?action=playlist_songs")
    fun getPlaylistSongs(
        @Query("auth") auth: String,
        @Query("filter") playlistId: String,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 0
    ): Call<SongsResponse>

    @GET("json.server.php?action=playlist_create")
    fun createPlaylist(
        @Query("auth") auth: String,
        @Query("name") name: String,
        @Query("type") type: String = "private"
    ): Call<PlaylistDto>

    @GET("json.server.php?action=playlist_add_song")
    fun addSongToPlaylist(
        @Query("auth") auth: String,
        @Query("filter") playlistId: String,
        @Query("song") songId: String,
        @Query("check") check: Int = 1
    ): Call<SuccessResponse>

    @GET("json.server.php?action=playlist_remove_song")
    fun removeSongFromPlaylist(
        @Query("auth") auth: String,
        @Query("filter") playlistId: String,
        @Query("song") songId: String
    ): Call<SuccessResponse>

    @GET("json.server.php?action=playlist_edit")
    fun editPlaylist(
        @Query("auth") auth: String,
        @Query("filter") playlistId: String,
        @Query("name") name: String? = null,
        @Query("type") type: String? = null,
        @Query("items") items: String? = null,
        @Query("tracks") tracks: String? = null
    ): Call<SuccessResponse>

    @GET("json.server.php?action=playlist_delete")
    fun deletePlaylist(
        @Query("auth") auth: String,
        @Query("filter") playlistId: String
    ): Call<SuccessResponse>

    @GET("json.server.php?action=genres")
    fun getGenres(
        @Query("auth") auth: String,
        @Query("filter") filter: String? = null,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 0
    ): Call<GenresResponse>

    @GET("json.server.php?action=tags")
    fun getTags(
        @Query("auth") auth: String,
        @Query("filter") filter: String? = null,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 0
    ): Call<GenresResponse>

    @GET("json.server.php?action=genre_songs")
    fun getGenreSongs(
        @Query("auth") auth: String,
        @Query("filter") genreId: String,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 50
    ): Call<SongsResponse>

    @GET("json.server.php?action=flag")
    fun flag(
        @Query("auth") auth: String,
        @Query("type") type: String,
        @Query("id") id: String,
        @Query("flag") flag: Int
    ): Call<SuccessResponse>

    @GET("json.server.php?action=rate")
    fun rate(
        @Query("auth") auth: String,
        @Query("type") type: String,
        @Query("id") id: String,
        @Query("rating") rating: Int
    ): Call<SuccessResponse>

    @GET("json.server.php?action=record_play")
    fun recordPlay(
        @Query("auth") auth: String,
        @Query("id") songId: String,
        @Query("date") date: Long
    ): Call<SuccessResponse>

    @GET("json.server.php?action=podcasts")
    fun getPodcasts(
        @Query("auth") auth: String
    ): Call<PodcastsResponse>

    @GET("json.server.php?action=podcast_episodes")
    fun getPodcastEpisodes(
        @Query("auth") auth: String,
        @Query("filter") podcastId: String,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 50
    ): Call<PodcastEpisodesResponse>

    @GET("json.server.php?action=share_create")
    fun createShare(
        @Query("auth") auth: String,
        @Query("filter") id: String,
        @Query("type") type: String = "song",
        @Query("description") description: String? = null
    ): Call<ShareDto>
}
