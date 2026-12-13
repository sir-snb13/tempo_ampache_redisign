package com.cappielloantonio.tempo.subsonic.api.albumsonglist;

import android.util.Log;

import com.cappielloantonio.tempo.subsonic.RetrofitClient;
import com.cappielloantonio.tempo.subsonic.Subsonic;
import com.cappielloantonio.tempo.subsonic.base.ApiResponse;

import retrofit2.Call;

public class AlbumSongListClient {
    private static final String TAG = "BrowsingClient";

    private final Subsonic subsonic;
    private final AlbumSongListService albumSongListService;

    public AlbumSongListClient(Subsonic subsonic) {
        this.subsonic = subsonic;
        this.albumSongListService = subsonic.isAmpache() ? null : new RetrofitClient(subsonic).getRetrofit().create(AlbumSongListService.class);
    }

    public Call<ApiResponse> getAlbumList(String type, int size, int offset) {
        Log.d(TAG, "getAlbumList()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getAlbumList2(type, size, offset, null, null);
        return albumSongListService.getAlbumList(subsonic.getParams(), type, size, offset);
    }

    public Call<ApiResponse> getAlbumList2(String type, int size, int offset, Integer fromYear, Integer toYear) {
        Log.d(TAG, "getAlbumList2()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getAlbumList2(type, size, offset, fromYear, toYear);
        return albumSongListService.getAlbumList2(subsonic.getParams(), type, size, offset, fromYear, toYear);
    }

    public Call<ApiResponse> getRandomSongs(int size, Integer fromYear, Integer toYear) {
        Log.d(TAG, "getRandomSongs()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getRandomSongs(size, fromYear, toYear);
        return albumSongListService.getRandomSongs(subsonic.getParams(), size, fromYear, toYear);
    }

    public Call<ApiResponse> getSongsByGenre(String genre, int count, int offset) {
        Log.d(TAG, "getSongsByGenre()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getSongsByGenre(genre, count, offset);
        return albumSongListService.getSongsByGenre(subsonic.getParams(), genre, count, offset);
    }

    public Call<ApiResponse> getNowPlaying() {
        Log.d(TAG, "getNowPlaying()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().emptyOk();
        return albumSongListService.getNowPlaying(subsonic.getParams());
    }

    public Call<ApiResponse> getStarred() {
        Log.d(TAG, "getStarred()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getStarred2();
        return albumSongListService.getStarred(subsonic.getParams());
    }

    public Call<ApiResponse> getStarred2() {
        Log.d(TAG, "getStarred2()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getStarred2();
        return albumSongListService.getStarred2(subsonic.getParams());
    }
}
