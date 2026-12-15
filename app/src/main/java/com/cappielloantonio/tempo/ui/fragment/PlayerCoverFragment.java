package com.cappielloantonio.tempo.ui.fragment;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaBrowser;
import androidx.media3.session.SessionToken;

import com.cappielloantonio.tempo.databinding.InnerFragmentPlayerCoverBinding;
import com.cappielloantonio.tempo.glide.CustomGlideRequest;
import com.cappielloantonio.tempo.service.MediaService;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

@UnstableApi
public class PlayerCoverFragment extends Fragment {
    private static final long DOUBLE_TAP_SEEK_MS = 10_000L;

    private InnerFragmentPlayerCoverBinding bind;
    private ListenableFuture<MediaBrowser> mediaBrowserListenableFuture;
    private MediaBrowser mediaBrowser;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        bind = InnerFragmentPlayerCoverBinding.inflate(inflater, container, false);
        View view = bind.getRoot();

        initDoubleTapSeek();

        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        initializeBrowser();
        bindMediaController();
    }

    @Override
    public void onStop() {
        releaseBrowser();
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        if (bind != null) {
            bind.nowPlayingSongCoverImageView.setOnTouchListener(null);
            bind.seekRewindIndicator.animate().cancel();
            bind.seekForwardIndicator.animate().cancel();
        }
        super.onDestroyView();
        bind = null;
    }

    @SuppressLint("ClickableViewAccessibility")
    private void initDoubleTapSeek() {
        GestureDetector gestureDetector = new GestureDetector(requireContext(), new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(@NonNull MotionEvent e) {
                return true;
            }

            @Override
            public boolean onDoubleTap(@NonNull MotionEvent e) {
                return handleCoverDoubleTap(e);
            }
        });

        bind.nowPlayingSongCoverImageView.setOnTouchListener((v, event) -> gestureDetector.onTouchEvent(event));
    }

    private boolean handleCoverDoubleTap(@NonNull MotionEvent e) {
        if (bind == null || mediaBrowser == null || !mediaBrowser.isCurrentMediaItemSeekable()) {
            return false;
        }

        int width = bind.nowPlayingSongCoverImageView.getWidth();
        if (width <= 0) {
            return false;
        }

        long currentPos = mediaBrowser.getCurrentPosition();
        long duration = mediaBrowser.getDuration();

        if (e.getX() < width / 2f) {
            long target = Math.max(0L, currentPos - DOUBLE_TAP_SEEK_MS);
            mediaBrowser.seekTo(target);
            bind.nowPlayingSongCoverImageView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            showSeekIndicator(bind.seekRewindIndicator);
        } else {
            long target = currentPos + DOUBLE_TAP_SEEK_MS;
            if (duration > 0L) {
                target = Math.min(duration, target);
            }
            mediaBrowser.seekTo(target);
            bind.nowPlayingSongCoverImageView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            showSeekIndicator(bind.seekForwardIndicator);
        }

        return true;
    }

    private void showSeekIndicator(@NonNull View indicator) {
        indicator.animate().cancel();
        indicator.setVisibility(View.VISIBLE);
        indicator.setAlpha(0f);
        indicator.animate()
                .alpha(0.92f)
                .setDuration(120)
                .withEndAction(() -> {
                    if (bind == null) return;
                    indicator.animate()
                            .alpha(0f)
                            .setStartDelay(350)
                            .setDuration(220)
                            .withEndAction(() -> {
                                if (bind != null) {
                                    indicator.setVisibility(View.GONE);
                                }
                            })
                            .start();
                })
                .start();
    }

    private void initializeBrowser() {
        mediaBrowserListenableFuture = new MediaBrowser.Builder(requireContext(), new SessionToken(requireContext(), new ComponentName(requireContext(), MediaService.class))).buildAsync();
    }

    private void releaseBrowser() {
        if (mediaBrowserListenableFuture != null) {
            MediaBrowser.releaseFuture(mediaBrowserListenableFuture);
        }
        mediaBrowser = null;
    }

    private void bindMediaController() {
        mediaBrowserListenableFuture.addListener(() -> {
            try {
                mediaBrowser = mediaBrowserListenableFuture.get();
                setMediaBrowserListener(mediaBrowser);
            } catch (Exception exception) {
                exception.printStackTrace();
            }
        }, MoreExecutors.directExecutor());
    }

    private void setMediaBrowserListener(MediaBrowser mediaBrowser) {
        if (bind == null || !isAdded()) return;
        setCover(mediaBrowser.getMediaMetadata());

        mediaBrowser.addListener(new Player.Listener() {
            @Override
            public void onMediaMetadataChanged(@NonNull MediaMetadata mediaMetadata) {
                if (bind != null && isAdded()) {
                    setCover(mediaMetadata);
                }
            }
        });
    }

    private void setCover(MediaMetadata mediaMetadata) {
        if (bind == null || getContext() == null) return;
        CustomGlideRequest.Builder
                .from(requireContext(), mediaMetadata.extras != null ? mediaMetadata.extras.getString("coverArtId") : null, CustomGlideRequest.ResourceType.Song)
                .build()
                .into(bind.nowPlayingSongCoverImageView);
    }
}
