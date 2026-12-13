package com.cappielloantonio.tempo.subsonic.api.browsing;

import android.util.Log;

import com.cappielloantonio.tempo.subsonic.RetrofitClient;
import com.cappielloantonio.tempo.subsonic.Subsonic;
import com.cappielloantonio.tempo.subsonic.base.ApiResponse;

import retrofit2.Call;

public class BrowsingClient {
    private static final String TAG = "BrowsingClient";

    private final Subsonic subsonic;
    private final BrowsingService browsingService;

    public BrowsingClient(Subsonic subsonic) {
        this.subsonic = subsonic;
        this.browsingService = subsonic.isAmpache() ? null : new RetrofitClient(subsonic).getRetrofit().create(BrowsingService.class);
    }

    public Call<ApiResponse> getMusicFolders() {
        Log.d(TAG, "getMusicFolders()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().emptyOk();
        return browsingService.getMusicFolders(subsonic.getParams());
    }

    public Call<ApiResponse> getIndexes(String musicFolderId, Long ifModifiedSince) {
        Log.d(TAG, "getIndexes()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().emptyOk();
        return browsingService.getIndexes(subsonic.getParams(), musicFolderId, ifModifiedSince);
    }

    public Call<ApiResponse> getMusicDirectory(String id) {
        Log.d(TAG, "getMusicDirectory()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().emptyOk();
        return browsingService.getMusicDirectory(subsonic.getParams(), id);
    }

    public Call<ApiResponse> getGenres() {
        Log.d(TAG, "getGenres()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getGenres();
        return browsingService.getGenres(subsonic.getParams());
    }

    public Call<ApiResponse> getArtists() {
        Log.d(TAG, "getArtists()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getArtists();
        return browsingService.getArtists(subsonic.getParams());
    }

    public Call<ApiResponse> getArtist(String id) {
        Log.d(TAG, "getArtist()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getArtist(id);
        return browsingService.getArtist(subsonic.getParams(), id);
    }

    public Call<ApiResponse> getAlbum(String id) {
        Log.d(TAG, "getAlbum()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getAlbum(id);
        return browsingService.getAlbum(subsonic.getParams(), id);
    }

    public Call<ApiResponse> getSong(String id) {
        Log.d(TAG, "getSong()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getSong(id);
        return browsingService.getSong(subsonic.getParams(), id);
    }

    public Call<ApiResponse> getVideos() {
        Log.d(TAG, "getVideos()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().emptyOk();
        return browsingService.getVideos(subsonic.getParams());
    }

    public Call<ApiResponse> getVideoInfo(String id) {
        Log.d(TAG, "getVideoInfo()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().emptyOk();
        return browsingService.getVideoInfo(subsonic.getParams(), id);
    }

    public Call<ApiResponse> getArtistInfo(String id) {
        Log.d(TAG, "getArtistInfo()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getArtistInfo2(id);
        return browsingService.getArtistInfo(subsonic.getParams(), id);
    }

    public Call<ApiResponse> getArtistInfo2(String id) {
        Log.d(TAG, "getArtistInfo2()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getArtistInfo2(id);
        return browsingService.getArtistInfo2(subsonic.getParams(), id);
    }

    public Call<ApiResponse> getAlbumInfo(String id) {
        Log.d(TAG, "getAlbumInfo()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().emptyOk();
        return browsingService.getAlbumInfo(subsonic.getParams(), id);
    }

    public Call<ApiResponse> getAlbumInfo2(String id) {
        Log.d(TAG, "getAlbumInfo2()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().emptyOk();
        return browsingService.getAlbumInfo2(subsonic.getParams(), id);
    }

    public Call<ApiResponse> getSimilarSongs(String id, int count) {
        Log.d(TAG, "getSimilarSongs()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getSimilarSongs(id, count);
        return browsingService.getSimilarSongs(subsonic.getParams(), id, count);
    }

    public Call<ApiResponse> getSimilarSongs2(String id, int limit) {
        Log.d(TAG, "getSimilarSongs2()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getSimilarSongs2(id, limit);
        return browsingService.getSimilarSongs2(subsonic.getParams(), id, limit);
    }

    public Call<ApiResponse> getTopSongs(String artist, int count) {
        Log.d(TAG, "getTopSongs()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getTopSongs(artist, count);
        return browsingService.getTopSongs(subsonic.getParams(), artist, count);
    }
}
