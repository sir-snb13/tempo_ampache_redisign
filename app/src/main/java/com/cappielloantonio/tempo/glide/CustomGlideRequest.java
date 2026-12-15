package com.cappielloantonio.tempo.glide;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;

import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestBuilder;
import com.bumptech.glide.RequestManager;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.bumptech.glide.request.RequestOptions;
import com.bumptech.glide.signature.ObjectKey;
import com.cappielloantonio.tempo.App;
import com.cappielloantonio.tempo.R;
import com.cappielloantonio.tempo.util.Preferences;
import com.cappielloantonio.tempo.util.Util;
import com.google.android.material.elevation.SurfaceColors;

import java.util.Map;

public class CustomGlideRequest {
    private static final String TAG = "CustomGlideRequest";

    public static final int CORNER_RADIUS = Preferences.isCornerRoundingEnabled() ? Preferences.getRoundedCornerSize() : 1;

    public static final DiskCacheStrategy DEFAULT_DISK_CACHE_STRATEGY = DiskCacheStrategy.RESOURCE;

    /**
     * Reuses the parent album's coverArtId for tracks on Subsonic/Navidrome (mf-* -> al-<albumId>)
     * so all tracks in an album share ONE single cached cover image instead of downloading/caching N copies.
     */
    @Nullable
    public static String resolveSongCoverArtId(@Nullable String coverArtId, @Nullable String albumId) {
        if (albumId != null && !albumId.trim().isEmpty()) {
            if (!App.getSubsonicClientInstance(false).isAmpache()) {
                if (coverArtId == null || coverArtId.trim().isEmpty() || coverArtId.startsWith("mf-")) {
                    return "al-" + albumId;
                }
            }
        }
        return coverArtId;
    }

    private static String normalizeCacheKey(@Nullable String item, int size) {
        String serverId = Preferences.getServerId();
        String base = item != null ? item : "";
        // Strip rotating auth/token query params if item is an Ampache URL
        if (base.contains("auth=")) {
            base = base.replaceAll("([?&])auth=[^&]*", "$1");
        }
        return (serverId != null ? serverId : "default") + "|" + base + "|" + size + "|v2";
    }

    private static final class StableGlideUrl extends GlideUrl {
        private final String stableKey;

        StableGlideUrl(String url, String stableKey) {
            super(url);
            this.stableKey = stableKey;
        }

        @Override
        public String getCacheKey() {
            return stableKey;
        }
    }

    public enum ResourceType {
        Unknown,
        Album,
        Artist,
        Folder,
        Directory,
        Playlist,
        Podcast,
        Radio,
        Song,
    }

    public static int getCornerRadiusPx(Context context) {
        if (!Preferences.isCornerRoundingEnabled()) return 1;
        return Math.max(1, Math.round(14f * context.getResources().getDisplayMetrics().density));
    }

    public static RequestOptions createRequestOptions(Context context, String item, ResourceType type) {
        Drawable roundedPlaceholder = AppCompatResources.getDrawable(context, R.drawable.bg_cover_placeholder);
        return new RequestOptions()
                .placeholder(roundedPlaceholder != null ? roundedPlaceholder : new ColorDrawable(SurfaceColors.SURFACE_5.getColor(context)))
                .fallback(getPlaceholder(context, type))
                .error(getPlaceholder(context, type))
                .diskCacheStrategy(DEFAULT_DISK_CACHE_STRATEGY)
                .signature(new ObjectKey(item != null ? item : 0))
                .transform(new CenterCrop());
    }

    @Nullable
    private static Drawable getPlaceholder(Context context, ResourceType type) {
        switch (type) {
            case Album:
                return AppCompatResources.getDrawable(context, R.drawable.ic_placeholder_album);
            case Artist:
                return AppCompatResources.getDrawable(context, R.drawable.ic_placeholder_artist);
            case Folder:
                return AppCompatResources.getDrawable(context, R.drawable.ic_placeholder_folder);
            case Directory:
                return AppCompatResources.getDrawable(context, R.drawable.ic_placeholder_directory);
            case Playlist:
                return AppCompatResources.getDrawable(context, R.drawable.ic_placeholder_playlist);
            case Podcast:
                return AppCompatResources.getDrawable(context, R.drawable.ic_placeholder_podcast);
            case Radio:
                return AppCompatResources.getDrawable(context, R.drawable.ic_placeholder_radio);
            case Song:
                return AppCompatResources.getDrawable(context, R.drawable.ic_placeholder_song);
            default:
            case Unknown:
                return new ColorDrawable(SurfaceColors.SURFACE_5.getColor(context));
        }
    }

    public static String createUrl(String item, int size) {
        if (item == null || item.trim().isEmpty()) {
            return null;
        }

        if (App.getSubsonicClientInstance(false).isAmpache()) {
            String url = App.getSubsonicClientInstance(false)
                    .getAmpacheBackend()
                    .getSessionManager()
                    .buildArtUrl(item, "album", size);
            Log.d(TAG, "createUrl (Ampache): " + url);
            return url;
        }

        if (item.startsWith("http://") || item.startsWith("https://")) {
            return item;
        }

        Map<String, String> params = App.getSubsonicClientInstance(false).getParams();

        StringBuilder uri = new StringBuilder();

        uri.append(App.getSubsonicClientInstance(false).getUrl());
        uri.append("getCoverArt");

        if (params.containsKey("u") && params.get("u") != null)
            uri.append("?u=").append(Util.encode(params.get("u")));
        if (params.containsKey("p") && params.get("p") != null)
            uri.append("&p=").append(params.get("p"));
        if (params.containsKey("s") && params.get("s") != null)
            uri.append("&s=").append(params.get("s"));
        if (params.containsKey("t") && params.get("t") != null)
            uri.append("&t=").append(params.get("t"));
        if (params.containsKey("v") && params.get("v") != null)
            uri.append("&v=").append(params.get("v"));
        if (params.containsKey("c") && params.get("c") != null)
            uri.append("&c=").append(params.get("c"));
        if (size != -1)
            uri.append("&size=").append(size);

        uri.append("&id=").append(item);

        Log.d(TAG, "createUrl() " + uri);

        return uri.toString();
    }

    public static class Builder {
        private final RequestManager requestManager;
        private final RequestOptions requestOptions;
        private Object item;

        private Builder(Context context, String item, ResourceType type) {
            this.requestManager = Glide.with(context);
            int size = Preferences.getImageSize();
            if (size <= 0) {
                size = 600;
            }

            if (item != null && !Preferences.isDataSavingMode()) {
                String url = createUrl(item, size);
                if (url != null && !url.trim().isEmpty()) {
                    this.item = new StableGlideUrl(url, normalizeCacheKey(item, size));
                }
            }

            this.requestOptions = createRequestOptions(context, normalizeCacheKey(item, size), type);
        }

        public static Builder from(Context context, String item, ResourceType type) {
            return new Builder(context, item, type);
        }

        public static Builder fromSong(Context context, @Nullable com.cappielloantonio.tempo.subsonic.models.Child song) {
            String coverId = song != null ? resolveSongCoverArtId(song.getCoverArtId(), song.getAlbumId()) : null;
            return new Builder(context, coverId, ResourceType.Song);
        }

        public RequestBuilder<Drawable> build() {
            return requestManager
                    .load(item)
                    .apply(requestOptions)
                    .transition(DrawableTransitionOptions.withCrossFade());
        }
    }
}
