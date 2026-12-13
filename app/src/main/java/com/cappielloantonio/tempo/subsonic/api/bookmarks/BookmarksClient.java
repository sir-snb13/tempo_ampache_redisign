package com.cappielloantonio.tempo.subsonic.api.bookmarks;

import android.util.Log;

import com.cappielloantonio.tempo.subsonic.RetrofitClient;
import com.cappielloantonio.tempo.subsonic.Subsonic;
import com.cappielloantonio.tempo.subsonic.base.ApiResponse;

import java.util.List;

import retrofit2.Call;

public class BookmarksClient {
    private static final String TAG = "BookmarksClient";

    private final Subsonic subsonic;
    private final BookmarksService bookmarksService;

    public BookmarksClient(Subsonic subsonic) {
        this.subsonic = subsonic;
        this.bookmarksService = subsonic.isAmpache() ? null : new RetrofitClient(subsonic).getRetrofit().create(BookmarksService.class);
    }

    public Call<ApiResponse> getPlayQueue() {
        Log.d(TAG, "getPlayQueue()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().emptyOk();
        return bookmarksService.getPlayQueue(subsonic.getParams());
    }

    public Call<ApiResponse> savePlayQueue(List<String> ids, String current, long position) {
        Log.d(TAG, "savePlayQueue()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().emptyOk();
        return bookmarksService.savePlayQueue(subsonic.getParams(), ids, current, position);
    }
}
