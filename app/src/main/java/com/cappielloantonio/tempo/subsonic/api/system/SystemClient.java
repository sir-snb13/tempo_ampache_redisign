package com.cappielloantonio.tempo.subsonic.api.system;

import android.util.Log;

import com.cappielloantonio.tempo.subsonic.RetrofitClient;
import com.cappielloantonio.tempo.subsonic.Subsonic;
import com.cappielloantonio.tempo.subsonic.base.ApiResponse;

import retrofit2.Call;

public class SystemClient {
    private static final String TAG = "SystemClient";

    private final Subsonic subsonic;
    private final SystemService systemService;

    public SystemClient(Subsonic subsonic) {
        this.subsonic = subsonic;
        this.systemService = subsonic.isAmpache() ? null : new RetrofitClient(subsonic).getRetrofit().create(SystemService.class);
    }

    public Call<ApiResponse> ping() {
        Log.d(TAG, "ping()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().ping();
        return systemService.ping(subsonic.getParams());
    }

    public Call<ApiResponse> getLicense() {
        Log.d(TAG, "getLicense()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getLicense();
        return systemService.getLicense(subsonic.getParams());
    }

    public Call<ApiResponse> getOpenSubsonicExtensions() {
        Log.d(TAG, "getOpenSubsonicExtensions()");
        if (subsonic.isAmpache()) return subsonic.getAmpacheBackend().getOpenSubsonicExtensions();
        return systemService.getOpenSubsonicExtensions(subsonic.getParams());
    }
}
