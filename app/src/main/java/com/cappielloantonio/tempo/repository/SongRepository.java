package com.cappielloantonio.tempo.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.MutableLiveData;

import com.cappielloantonio.tempo.App;
import com.cappielloantonio.tempo.subsonic.base.ApiResponse;
import com.cappielloantonio.tempo.subsonic.models.Child;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SongRepository {
    private static final String TAG = "SongRepository";

    public MutableLiveData<List<Child>> getStarredSongs(boolean random, int size) {
        MutableLiveData<List<Child>> starredSongs = new MutableLiveData<>(Collections.emptyList());

        App.getSubsonicClientInstance(false)
                .getAlbumSongListClient()
                .getStarred2()
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().getSubsonicResponse().getStarred2() != null) {
                            List<Child> songs = response.body().getSubsonicResponse().getStarred2().getSongs();

                            if (songs != null) {
                                if (!random) {
                                    starredSongs.setValue(songs);
                                } else {
                                    Collections.shuffle(songs);
                                    starredSongs.setValue(songs.subList(0, Math.min(size, songs.size())));
                                }
                            }
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {

                    }
                });

        return starredSongs;
    }

    public MutableLiveData<List<Child>> getInstantMix(String id, int count) {
        MutableLiveData<List<Child>> instantMix = new MutableLiveData<>();

        App.getSubsonicClientInstance(false)
                .getBrowsingClient()
                .getSimilarSongs2(id, count)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().getSubsonicResponse().getSimilarSongs2() != null) {
                            instantMix.setValue(response.body().getSubsonicResponse().getSimilarSongs2().getSongs());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                        instantMix.setValue(null);
                    }
                });

        return instantMix;
    }

    public MutableLiveData<List<Child>> getRandomSample(int number, Integer fromYear, Integer toYear) {
        MutableLiveData<List<Child>> randomSongsSample = new MutableLiveData<>();

        App.getSubsonicClientInstance(false)
                .getAlbumSongListClient()
                .getRandomSongs(number, fromYear, toYear)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        List<Child> songs = new ArrayList<>();

                        if (response.isSuccessful() && response.body() != null && response.body().getSubsonicResponse().getRandomSongs() != null && response.body().getSubsonicResponse().getRandomSongs().getSongs() != null) {
                            songs.addAll(response.body().getSubsonicResponse().getRandomSongs().getSongs());
                        }

                        randomSongsSample.setValue(songs);
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {

                    }
                });

        return randomSongsSample;
    }

    public MutableLiveData<List<Child>> getMostPlayedSongs(int count) {
        MutableLiveData<List<Child>> mostPlayed = new MutableLiveData<>(Collections.emptyList());
        com.cappielloantonio.tempo.subsonic.Subsonic subsonic = App.getSubsonicClientInstance(false);

        if (subsonic.isAmpache()) {
            subsonic.getAmpacheBackend().getMostPlayedSongs(count).enqueue(new Callback<ApiResponse>() {
                @Override
                public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                    if (response.isSuccessful() && response.body() != null
                            && response.body().getSubsonicResponse().getRandomSongs() != null
                            && response.body().getSubsonicResponse().getRandomSongs().getSongs() != null) {
                        mostPlayed.setValue(response.body().getSubsonicResponse().getRandomSongs().getSongs());
                    }
                }

                @Override
                public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                }
            });
            return mostPlayed;
        }

        // For Subsonic/OpenSubsonic: pull songs from the user's most frequently played albums
        subsonic.getAlbumSongListClient()
                .getAlbumList2("frequent", 10, 0, null, null)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (!response.isSuccessful() || response.body() == null
                                || response.body().getSubsonicResponse().getAlbumList2() == null
                                || response.body().getSubsonicResponse().getAlbumList2().getAlbums() == null) {
                            return;
                        }
                        List<com.cappielloantonio.tempo.subsonic.models.AlbumID3> albums =
                                response.body().getSubsonicResponse().getAlbumList2().getAlbums();
                        if (albums.isEmpty()) return;

                        final List<Child> collected = Collections.synchronizedList(new ArrayList<>());
                        final java.util.concurrent.atomic.AtomicInteger remaining = new java.util.concurrent.atomic.AtomicInteger(albums.size());

                        for (com.cappielloantonio.tempo.subsonic.models.AlbumID3 album : albums) {
                            if (album == null || album.getId() == null) {
                                if (remaining.decrementAndGet() == 0) {
                                    postSortedMostPlayed(collected, count, mostPlayed);
                                }
                                continue;
                            }
                            subsonic.getBrowsingClient().getAlbum(album.getId()).enqueue(new Callback<ApiResponse>() {
                                @Override
                                public void onResponse(@NonNull Call<ApiResponse> call2, @NonNull Response<ApiResponse> resp2) {
                                    if (resp2.isSuccessful() && resp2.body() != null
                                            && resp2.body().getSubsonicResponse().getAlbum() != null
                                            && resp2.body().getSubsonicResponse().getAlbum().getSongs() != null) {
                                        for (Child s : resp2.body().getSubsonicResponse().getAlbum().getSongs()) {
                                            if (s != null && s.getPlayCount() != null && s.getPlayCount() > 0) {
                                                collected.add(s);
                                            }
                                        }
                                    }
                                    if (remaining.decrementAndGet() == 0) {
                                        postSortedMostPlayed(collected, count, mostPlayed);
                                    }
                                }

                                @Override
                                public void onFailure(@NonNull Call<ApiResponse> call2, @NonNull Throwable t2) {
                                    if (remaining.decrementAndGet() == 0) {
                                        postSortedMostPlayed(collected, count, mostPlayed);
                                    }
                                }
                            });
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                    }
                });

        return mostPlayed;
    }

    private void postSortedMostPlayed(List<Child> collected, int count, MutableLiveData<List<Child>> target) {
        java.util.LinkedHashMap<String, Child> dedup = new java.util.LinkedHashMap<>();
        synchronized (collected) {
            for (Child s : collected) {
                if (s != null && s.getId() != null) {
                    Child existing = dedup.get(s.getId());
                    if (existing == null || (s.getPlayCount() != null && (existing.getPlayCount() == null || s.getPlayCount() > existing.getPlayCount()))) {
                        dedup.put(s.getId(), s);
                    }
                }
            }
        }
        List<Child> sorted = new ArrayList<>(dedup.values());
        sorted.sort(java.util.Comparator.comparing(Child::getPlayCount, java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())));
        if (count > 0 && sorted.size() > count) {
            sorted = new ArrayList<>(sorted.subList(0, count));
        }
        target.postValue(sorted);
    }

    public void scrobble(String id, boolean submission) {
        if (submission) {
            com.cappielloantonio.tempo.service.OfflineScrobbleManager.enqueuePlay(id);
            return;
        }
        App.getSubsonicClientInstance(false)
                .getMediaAnnotationClient()
                .scrobble(id, false)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {

                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {

                    }
                });
    }

    public void setRating(String id, int rating) {
        App.getSubsonicClientInstance(false)
                .getMediaAnnotationClient()
                .setRating(id, rating)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {

                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {

                    }
                });
    }

    public MutableLiveData<List<Child>> getSongsByGenre(String id, int page) {
        MutableLiveData<List<Child>> songsByGenre = new MutableLiveData<>();

        App.getSubsonicClientInstance(false)
                .getAlbumSongListClient()
                .getSongsByGenre(id, 100, 100 * page)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().getSubsonicResponse().getSongsByGenre() != null) {
                            songsByGenre.setValue(response.body().getSubsonicResponse().getSongsByGenre().getSongs());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {

                    }
                });

        return songsByGenre;
    }

    public MutableLiveData<List<Child>> getSongsByGenres(ArrayList<String> genresId) {
        MutableLiveData<List<Child>> songsByGenre = new MutableLiveData<>();
        List<Child> accumulated = new ArrayList<>();

        for (String id : genresId)
            App.getSubsonicClientInstance(false)
                    .getAlbumSongListClient()
                    .getSongsByGenre(id, 500, 0)
                    .enqueue(new Callback<ApiResponse>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                            if (response.isSuccessful() && response.body() != null
                                    && response.body().getSubsonicResponse() != null
                                    && response.body().getSubsonicResponse().getSongsByGenre() != null
                                    && response.body().getSubsonicResponse().getSongsByGenre().getSongs() != null) {
                                accumulated.addAll(response.body().getSubsonicResponse().getSongsByGenre().getSongs());
                                songsByGenre.setValue(new ArrayList<>(accumulated));
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {

                        }
                    });

        return songsByGenre;
    }

    public MutableLiveData<Child> getSong(String id) {
        MutableLiveData<Child> song = new MutableLiveData<>();

        App.getSubsonicClientInstance(false)
                .getBrowsingClient()
                .getSong(id)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            song.setValue(response.body().getSubsonicResponse().getSong());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {

                    }
                });

        return song;
    }

    public MutableLiveData<String> getSongLyrics(Child song) {
        MutableLiveData<String> lyrics = new MutableLiveData<>(null);

        App.getSubsonicClientInstance(false)
                .getMediaRetrievalClient()
                .getLyrics(song.getArtist(), song.getTitle())
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().getSubsonicResponse().getLyrics() != null) {
                            lyrics.setValue(response.body().getSubsonicResponse().getLyrics().getValue());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {

                    }
                });

        return lyrics;
    }
}
