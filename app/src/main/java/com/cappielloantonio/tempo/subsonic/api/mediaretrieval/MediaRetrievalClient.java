package com.cappielloantonio.tempo.subsonic.api.mediaretrieval;

import android.util.Log;

import com.cappielloantonio.tempo.subsonic.RetrofitClient;
import com.cappielloantonio.tempo.subsonic.Subsonic;
import com.cappielloantonio.tempo.subsonic.base.ApiResponse;

import retrofit2.Call;

public class MediaRetrievalClient {
    private static final String TAG = "MediaRetrievalClient";

    private final Subsonic subsonic;
    private final MediaRetrievalService mediaRetrievalService;

    public MediaRetrievalClient(Subsonic subsonic) {
        this.subsonic = subsonic;
        this.mediaRetrievalService = subsonic.isAmpache() ? null : new RetrofitClient(subsonic).getRetrofit().create(MediaRetrievalService.class);
    }

    public Call<ApiResponse> stream(String id, Integer maxBitRate, String format) {
        Log.d(TAG, "stream()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().emptyOk();
        return mediaRetrievalService.stream(subsonic.getParams(), id, maxBitRate, format);
    }

    public Call<ApiResponse> download(String id) {
        Log.d(TAG, "download()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().emptyOk();
        return mediaRetrievalService.download(subsonic.getParams(), id);
    }

    public Call<ApiResponse> getLyrics(String artist, String title) {
        Log.d(TAG, "getLyrics()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getLyrics(artist, title);
        return mediaRetrievalService.getLyrics(subsonic.getParams(), artist, title);
    }
}
