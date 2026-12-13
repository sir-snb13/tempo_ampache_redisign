package com.cappielloantonio.tempo.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.cappielloantonio.tempo.App;
import com.cappielloantonio.tempo.subsonic.base.ApiResponse;
import com.cappielloantonio.tempo.subsonic.models.ArtistID3;
import com.cappielloantonio.tempo.subsonic.models.IndexID3;
import com.cappielloantonio.tempo.util.Preferences;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;

public class ArtistCatalogueViewModel extends AndroidViewModel {
    private static final long CACHE_TTL_MS = 5 * 60 * 1000L;

    private final MutableLiveData<List<ArtistID3>> artistList = new MutableLiveData<>(new ArrayList<>());
    private String cachedServerId = null;
    private long lastLoadedAtMs = 0L;
    private boolean isLoading = false;

    public ArtistCatalogueViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<List<ArtistID3>> getArtistList() {
        return artistList;
    }

    public void loadArtists() {
        loadArtists(false);
    }

    public void loadArtists(boolean forceRefresh) {
        String currentServerId = Preferences.getServerId();
        boolean cacheValid = !forceRefresh
                && currentServerId != null
                && currentServerId.equals(cachedServerId)
                && artistList.getValue() != null
                && !artistList.getValue().isEmpty()
                && (System.currentTimeMillis() - lastLoadedAtMs) < CACHE_TTL_MS;
        if (cacheValid || isLoading) {
            return;
        }
        isLoading = true;
        App.getSubsonicClientInstance(false)
                .getBrowsingClient()
                .getArtists()
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull retrofit2.Response<ApiResponse> response) {
                        isLoading = false;
                        if (response.isSuccessful() && response.body() != null && response.body().getSubsonicResponse().getArtists() != null) {
                            List<ArtistID3> artists = new ArrayList<>();

                            if (response.body().getSubsonicResponse().getArtists().getIndices() != null) {
                                for (IndexID3 index : response.body().getSubsonicResponse().getArtists().getIndices()) {
                                    if (index.getArtists() != null) {
                                        artists.addAll(index.getArtists());
                                    }
                                }
                            }

                            cachedServerId = currentServerId;
                            lastLoadedAtMs = System.currentTimeMillis();
                            artistList.setValue(artists);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                        isLoading = false;
                    }
                });
    }
}
