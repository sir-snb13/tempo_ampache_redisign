package com.cappielloantonio.tempo.glide;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.cappielloantonio.tempo.App;
import com.cappielloantonio.tempo.R;
import com.cappielloantonio.tempo.subsonic.base.ApiResponse;
import com.cappielloantonio.tempo.subsonic.models.AlbumID3;
import com.cappielloantonio.tempo.subsonic.models.ArtistID3;
import com.cappielloantonio.tempo.subsonic.models.ArtistWithAlbumsID3;
import com.cappielloantonio.tempo.util.Preferences;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Loads artist cover art and automatically falls back to one of the artist's album covers
 * whenever the artist has no cover art or the artist image fails to load.
 */
public final class ArtistCoverArtHelper {
    private static final String NO_ALBUM_ART_SENTINEL = "__NO_ALBUM_ART__";
    private static final String DISK_PREFS_NAME = "artist_cover_fallback_cache";
    private static final LruCache<String, String> albumArtCache = new LruCache<>(500);
    private static final Map<String, List<PendingTarget>> inFlight = new ConcurrentHashMap<>();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    private static String diskKey(@NonNull String artistId) {
        String serverId = Preferences.getServerId();
        return (serverId != null ? serverId : "default") + "_" + artistId;
    }

    @Nullable
    private static String readDiskCache(@NonNull Context context, @NonNull String artistId) {
        try {
            return context.getApplicationContext()
                    .getSharedPreferences(DISK_PREFS_NAME, Context.MODE_PRIVATE)
                    .getString(diskKey(artistId), null);
        } catch (Exception e) {
            return null;
        }
    }

    private static void writeDiskCache(@Nullable Context context, @NonNull String artistId, @NonNull String coverArtId) {
        Context ctx = context != null ? context.getApplicationContext() : App.getContext();
        if (ctx == null) return;
        try {
            ctx.getSharedPreferences(DISK_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(diskKey(artistId), coverArtId)
                    .apply();
        } catch (Exception ignored) {
        }
    }

    private static class PendingTarget {
        final WeakReference<Context> contextRef;
        final WeakReference<ImageView> imageViewRef;

        PendingTarget(Context context, ImageView imageView) {
            this.contextRef = new WeakReference<>(context);
            this.imageViewRef = new WeakReference<>(imageView);
        }
    }

    private ArtistCoverArtHelper() {
    }

    public static void clearCache() {
        albumArtCache.evictAll();
        inFlight.clear();
    }

    public static void putCachedFallback(@Nullable String artistId, @Nullable String albumCoverArtId) {
        if (artistId != null && !artistId.isEmpty() && albumCoverArtId != null && !albumCoverArtId.isEmpty()) {
            albumArtCache.put(artistId, albumCoverArtId);
            writeDiskCache(null, artistId, albumCoverArtId);
        }
    }

    public static void loadArtistCover(@NonNull Context context, @Nullable ArtistID3 artist, @NonNull ImageView target) {
        if (artist == null) {
            CustomGlideRequest.Builder
                    .from(context, null, CustomGlideRequest.ResourceType.Artist)
                    .build()
                    .into(target);
            return;
        }
        loadArtistCover(context, artist.getId(), artist.getCoverArtId(), target);
    }

    public static void loadArtistCover(@NonNull Context context, @Nullable String artistId, @Nullable String coverArtId, @NonNull ImageView target) {
        target.setTag(R.id.artist_cover_fallback_tag, artistId);

        if (Preferences.isDataSavingMode()) {
            CustomGlideRequest.Builder
                    .from(context, null, CustomGlideRequest.ResourceType.Artist)
                    .build()
                    .into(target);
            return;
        }

        boolean hasCover = coverArtId != null && !coverArtId.trim().isEmpty();
        if (!hasCover) {
            loadFromArtistAlbums(context, artistId, target);
            return;
        }

        CustomGlideRequest.Builder
                .from(context, coverArtId, CustomGlideRequest.ResourceType.Artist)
                .build()
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException e, @Nullable Object model, @NonNull Target<Drawable> glideTarget, boolean isFirstResource) {
                        if (artistId != null && !artistId.isEmpty()) {
                            mainHandler.post(() -> {
                                if (!target.isAttachedToWindow()) return;
                                if (context instanceof android.app.Activity && ((android.app.Activity) context).isDestroyed()) return;
                                if (artistId.equals(target.getTag(R.id.artist_cover_fallback_tag))) {
                                    loadFromArtistAlbums(context, artistId, target);
                                }
                            });
                        }
                        return false;
                    }

                    @Override
                    public boolean onResourceReady(@NonNull Drawable resource, @NonNull Object model, Target<Drawable> glideTarget, @NonNull DataSource dataSource, boolean isFirstResource) {
                        return false;
                    }
                })
                .into(target);
    }

    private static void loadFromArtistAlbums(@NonNull Context context, @Nullable String artistId, @NonNull ImageView target) {
        if (artistId == null || artistId.trim().isEmpty()) {
            CustomGlideRequest.Builder
                    .from(context, null, CustomGlideRequest.ResourceType.Artist)
                    .build()
                    .into(target);
            return;
        }

        String cached = albumArtCache.get(artistId);
        if (cached == null) {
            String fromDisk = readDiskCache(context, artistId);
            if (fromDisk != null && !fromDisk.isEmpty()) {
                cached = fromDisk;
                albumArtCache.put(artistId, fromDisk);
            }
        }
        if (cached != null) {
            String artToLoad = NO_ALBUM_ART_SENTINEL.equals(cached) ? null : cached;
            CustomGlideRequest.Builder
                    .from(context, artToLoad, CustomGlideRequest.ResourceType.Artist)
                    .build()
                    .into(target);
            return;
        }

        // Show placeholder while fetching artist's albums
        CustomGlideRequest.Builder
                .from(context, null, CustomGlideRequest.ResourceType.Artist)
                .build()
                .into(target);

        synchronized (inFlight) {
            List<PendingTarget> waiting = inFlight.get(artistId);
            if (waiting != null) {
                waiting.add(new PendingTarget(context, target));
                return;
            }
            List<PendingTarget> list = new ArrayList<>();
            list.add(new PendingTarget(context, target));
            inFlight.put(artistId, list);
        }

        App.getSubsonicClientInstance(false)
                .getBrowsingClient()
                .getArtist(artistId)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        String fallbackArt = null;
                        if (response.isSuccessful() && response.body() != null && response.body().getSubsonicResponse() != null) {
                            ArtistWithAlbumsID3 artistWithAlbums = response.body().getSubsonicResponse().getArtist();
                            if (artistWithAlbums != null && artistWithAlbums.getAlbums() != null) {
                                for (AlbumID3 album : artistWithAlbums.getAlbums()) {
                                    if (album != null && album.getCoverArtId() != null && !album.getCoverArtId().trim().isEmpty()) {
                                        fallbackArt = album.getCoverArtId();
                                        break;
                                    }
                                }
                            }
                        }

                        albumArtCache.put(artistId, fallbackArt != null ? fallbackArt : NO_ALBUM_ART_SENTINEL);
                        if (fallbackArt != null && !fallbackArt.isEmpty()) {
                            writeDiskCache(context, artistId, fallbackArt);
                        }
                        deliverFallback(artistId, fallbackArt);
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                        deliverFallback(artistId, null);
                    }
                });
    }

    private static void deliverFallback(@NonNull String artistId, @Nullable String fallbackArt) {
        List<PendingTarget> targets;
        synchronized (inFlight) {
            targets = inFlight.remove(artistId);
        }
        if (targets == null || fallbackArt == null) {
            return;
        }

        mainHandler.post(() -> {
            for (PendingTarget pt : targets) {
                Context ctx = pt.contextRef.get();
                ImageView iv = pt.imageViewRef.get();
                if (ctx != null && iv != null && artistId.equals(iv.getTag(R.id.artist_cover_fallback_tag))) {
                    try {
                        CustomGlideRequest.Builder
                                .from(ctx, fallbackArt, CustomGlideRequest.ResourceType.Artist)
                                .build()
                                .into(iv);
                    } catch (Exception ignored) {
                    }
                }
            }
        });
    }
}
