package com.cappielloantonio.tempo.ui.fragment;

import android.content.ComponentName;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaBrowser;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.viewpager2.widget.ViewPager2;

import com.cappielloantonio.tempo.R;
import com.cappielloantonio.tempo.databinding.FragmentPlayerBottomSheetBinding;
import com.cappielloantonio.tempo.glide.CustomGlideRequest;
import com.cappielloantonio.tempo.service.MediaManager;
import com.cappielloantonio.tempo.service.MediaService;
import com.cappielloantonio.tempo.subsonic.models.PlayQueue;
import com.cappielloantonio.tempo.ui.activity.MainActivity;
import com.cappielloantonio.tempo.ui.fragment.pager.PlayerControllerVerticalPager;
import com.cappielloantonio.tempo.util.Constants;
import com.cappielloantonio.tempo.util.MusicUtil;
import com.cappielloantonio.tempo.util.Preferences;
import com.cappielloantonio.tempo.viewmodel.PlayerBottomSheetViewModel;
import com.google.android.material.elevation.SurfaceColors;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import java.util.Objects;
import java.util.stream.IntStream;

@OptIn(markerClass = UnstableApi.class)
public class PlayerBottomSheetFragment extends Fragment {
    private FragmentPlayerBottomSheetBinding bind;

    private PlayerBottomSheetViewModel playerBottomSheetViewModel;
    private ListenableFuture<MediaBrowser> mediaBrowserListenableFuture;

    private Handler progressBarHandler;
    private Runnable progressBarRunnable;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        bind = FragmentPlayerBottomSheetBinding.inflate(inflater, container, false);
        View view = bind.getRoot();

        playerBottomSheetViewModel = new ViewModelProvider(requireActivity()).get(PlayerBottomSheetViewModel.class);

        customizeBottomSheetBackground();
        customizeBottomSheetAction();
        initViewPager();
        setHeaderBookmarksButton();

        return view;
    }

    @Override
    public void onStart() {
        super.onStart();

        initializeMediaBrowser();
        bindMediaController();
    }

    @Override
    public void onStop() {
        stopProgressBarHandler();
        releaseMediaBrowser();
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        stopProgressBarHandler();
        super.onDestroyView();
        bind = null;
    }

    private void stopProgressBarHandler() {
        if (progressBarHandler != null && progressBarRunnable != null) {
            progressBarHandler.removeCallbacks(progressBarRunnable);
        }
        progressBarHandler = null;
        progressBarRunnable = null;
    }

    private void customizeBottomSheetBackground() {
        bind.playerHeaderLayout.getRoot().setBackgroundResource(R.drawable.bg_glass_mini_player);
        bind.playerHeaderLayout.getRoot().setClipToOutline(true);

        // Start collapsed with player body INVISIBLE (never GONE, to avoid requestLayout() aborting BottomSheet drags)
        bind.playerBodyLayout.getRoot().setAlpha(0f);
        bind.playerBodyLayout.getRoot().setVisibility(View.INVISIBLE);

        // GPU-accelerated blur for the ambient album art backdrop (Android 12+ / API 31+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            bind.playerBodyLayout.playerAmbientBackdrop.setRenderEffect(
                    RenderEffect.createBlurEffect(48f, 48f, Shader.TileMode.CLAMP)
            );
        }

        // Pad ViewPager inside full-screen player for status & nav bars while backdrop fills 100% edge-to-edge
        ViewCompat.setOnApplyWindowInsetsListener(bind.playerBodyLayout.playerBodyBottomSheetViewPager, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), bars.top, v.getPaddingRight(), bars.bottom);
            return windowInsets;
        });
    }

    private void customizeBottomSheetAction() {
        View header = bind.playerHeaderLayout.getRoot();
        final float density = header.getResources().getDisplayMetrics().density;
        final float horizontalSwipeThreshold = 48f * density;
        final float touchSlop = android.view.ViewConfiguration.get(header.getContext()).getScaledTouchSlop();

        header.setOnClickListener(view -> ((MainActivity) requireActivity()).expandBottomSheet());
        header.setOnTouchListener(new View.OnTouchListener() {
            private float downY = 0f;
            private float downX = 0f;
            private boolean isHorizontalSwipe = false;

            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        downY = e.getRawY();
                        downX = e.getRawX();
                        isHorizontalSwipe = false;
                        break;

                    case android.view.MotionEvent.ACTION_MOVE: {
                        float dx = e.getRawX() - downX;
                        float dy = e.getRawY() - downY;
                        if (!isHorizontalSwipe && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                            isHorizontalSwipe = true;
                            if (v.getParent() != null) {
                                v.getParent().requestDisallowInterceptTouchEvent(true);
                            }
                        }
                        break;
                    }

                    case android.view.MotionEvent.ACTION_UP: {
                        float dx = e.getRawX() - downX;
                        float dy = e.getRawY() - downY;
                        if (v.getParent() != null) {
                            v.getParent().requestDisallowInterceptTouchEvent(false);
                        }

                        boolean isExpanded = getActivity() instanceof MainActivity
                                && ((MainActivity) getActivity()).isBottomSheetExpanded();

                        if (!isExpanded && Math.abs(dx) >= horizontalSwipeThreshold && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                            skipTrackFromMiniPlayer(dx < 0f);
                            isHorizontalSwipe = false;
                            return true;
                        }

                        isHorizontalSwipe = false;
                        if (dy < -60f && Math.abs(dy) > Math.abs(dx) && getActivity() instanceof MainActivity) {
                            ((MainActivity) getActivity()).expandBottomSheet();
                            return true;
                        }
                        break;
                    }

                    case android.view.MotionEvent.ACTION_CANCEL:
                        isHorizontalSwipe = false;
                        if (v.getParent() != null) {
                            v.getParent().requestDisallowInterceptTouchEvent(false);
                        }
                        break;
                }
                return false;
            }
        });
    }

    private void skipTrackFromMiniPlayer(boolean next) {
        if (mediaBrowserListenableFuture == null || !isAdded()) return;
        mediaBrowserListenableFuture.addListener(() -> {
            try {
                if (mediaBrowserListenableFuture.isDone() && !mediaBrowserListenableFuture.isCancelled()) {
                    MediaBrowser browser = mediaBrowserListenableFuture.get();
                    if (browser != null) {
                        if (next && browser.hasNextMediaItem()) {
                            browser.seekToNext();
                        } else if (!next && browser.hasPreviousMediaItem()) {
                            browser.seekToPrevious();
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }, androidx.core.content.ContextCompat.getMainExecutor(requireContext()));
    }

    private void initViewPager() {
        ViewPager2 pager = bind.playerBodyLayout.playerBodyBottomSheetViewPager;
        pager.setOrientation(ViewPager2.ORIENTATION_VERTICAL);
        pager.setAdapter(new PlayerControllerVerticalPager(this));

        View internalChild = pager.getChildAt(0);
        if (internalChild instanceof androidx.recyclerview.widget.RecyclerView) {
            androidx.recyclerview.widget.RecyclerView rv = (androidx.recyclerview.widget.RecyclerView) internalChild;
            rv.setOverScrollMode(View.OVER_SCROLL_NEVER);
            rv.addOnItemTouchListener(new androidx.recyclerview.widget.RecyclerView.SimpleOnItemTouchListener() {
                private float downX = 0f;
                private float downY = 0f;
                private boolean trackingDownward = false;

                @Override
                public boolean onInterceptTouchEvent(@NonNull androidx.recyclerview.widget.RecyclerView view, @NonNull android.view.MotionEvent e) {
                    int action = e.getActionMasked();
                    if (action == android.view.MotionEvent.ACTION_DOWN) {
                        downX = e.getRawX();
                        downY = e.getRawY();
                        trackingDownward = (pager.getCurrentItem() == 0);
                    } else if (action == android.view.MotionEvent.ACTION_MOVE && trackingDownward) {
                        float dy = e.getRawY() - downY;
                        float dx = Math.abs(e.getRawX() - downX);
                        if (dy > 24f && dy > dx * 1.2f) {
                            android.view.ViewParent p = view.getParent();
                            while (p != null) {
                                p.requestDisallowInterceptTouchEvent(false);
                                p = p.getParent();
                            }
                        }
                    } else if (action == android.view.MotionEvent.ACTION_UP && trackingDownward) {
                        float dy = e.getRawY() - downY;
                        float dx = Math.abs(e.getRawX() - downX);
                        trackingDownward = false;
                        if (dy > 110f && dy > dx * 1.2f && getActivity() instanceof MainActivity) {
                            MainActivity act = (MainActivity) getActivity();
                            if (act.isBottomSheetExpanded()) {
                                act.collapseBottomSheet();
                            }
                        }
                    } else if (action == android.view.MotionEvent.ACTION_CANCEL) {
                        trackingDownward = false;
                    }
                    return false;
                }
            });
        }

        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                if (getActivity() instanceof MainActivity) {
                    // Only allow BottomSheet collapse drag on page 0; on Queue page (1), swiping down returns to page 0
                    ((MainActivity) getActivity()).setBottomSheetDraggableState(position == 0);
                }
            }
        });
    }

    private void initializeMediaBrowser() {
        mediaBrowserListenableFuture = new MediaBrowser.Builder(requireContext(), new SessionToken(requireContext(), new ComponentName(requireContext(), MediaService.class))).buildAsync();
    }

    private void releaseMediaBrowser() {
        MediaController.releaseFuture(mediaBrowserListenableFuture);
    }

    private void bindMediaController() {
        mediaBrowserListenableFuture.addListener(() -> {
            try {
                MediaBrowser mediaBrowser = mediaBrowserListenableFuture.get();

                setMediaControllerListener(mediaBrowser);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, MoreExecutors.directExecutor());
    }

    private void setMediaControllerListener(MediaBrowser mediaBrowser) {
        defineProgressBarHandler(mediaBrowser);
        setMediaControllerUI(mediaBrowser);
        setMetadata(mediaBrowser.getMediaMetadata());
        setContentDuration(mediaBrowser.getContentDuration());
        setPlayingState(mediaBrowser.isPlaying());
        setHeaderMediaController();
        setHeaderNavigationButtonsState(mediaBrowser.hasPreviousMediaItem(), mediaBrowser.hasNextMediaItem());

        mediaBrowser.addListener(new Player.Listener() {
            @Override
            public void onMediaMetadataChanged(@NonNull MediaMetadata mediaMetadata) {
                setMediaControllerUI(mediaBrowser);
                setMetadata(mediaMetadata);
                setContentDuration(mediaBrowser.getContentDuration());
            }

            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                setPlayingState(isPlaying);
            }

            @Override
            public void onSkipSilenceEnabledChanged(boolean skipSilenceEnabled) {
                Player.Listener.super.onSkipSilenceEnabledChanged(skipSilenceEnabled);
            }

            @Override
            public void onEvents(Player player, Player.Events events) {
                setHeaderNavigationButtonsState(mediaBrowser.hasPreviousMediaItem(), mediaBrowser.hasNextMediaItem());
            }
        });
    }

    private void setMetadata(MediaMetadata mediaMetadata) {
        if (mediaMetadata.extras != null) {
            playerBottomSheetViewModel.setLiveMedia(getViewLifecycleOwner(), mediaMetadata.extras.getString("type"), mediaMetadata.extras.getString("id"));
            playerBottomSheetViewModel.setLiveAlbum(getViewLifecycleOwner(), mediaMetadata.extras.getString("type"), mediaMetadata.extras.getString("albumId"));
            playerBottomSheetViewModel.setLiveArtist(getViewLifecycleOwner(), mediaMetadata.extras.getString("type"), mediaMetadata.extras.getString("artistId"));
            playerBottomSheetViewModel.setLiveDescription(mediaMetadata.extras.getString("description", null));

            bind.playerHeaderLayout.playerHeaderMediaTitleLabel.setText(mediaMetadata.extras.getString("title"));
            bind.playerHeaderLayout.playerHeaderMediaArtistLabel.setText(mediaMetadata.extras.getString("artist"));

            String coverArtId = mediaMetadata.extras.getString("coverArtId");
            CustomGlideRequest.Builder
                    .from(requireContext(), coverArtId, CustomGlideRequest.ResourceType.Song)
                    .build()
                    .into(bind.playerHeaderLayout.playerHeaderMediaCoverImage);

            // Load lightweight 96x96 thumbnail for the GPU-blurred ambient glass backdrop
            if (coverArtId != null && !coverArtId.isEmpty() && !Preferences.isDataSavingMode()) {
                String ambientUrl = CustomGlideRequest.createUrl(coverArtId, 128);
                Glide.with(requireContext())
                        .load(ambientUrl)
                        .override(96, 96)
                        .centerCrop()
                        .transition(DrawableTransitionOptions.withCrossFade(350))
                        .into(bind.playerBodyLayout.playerAmbientBackdrop);
            } else {
                bind.playerBodyLayout.playerAmbientBackdrop.setImageDrawable(null);
            }

            bind.playerHeaderLayout.playerHeaderMediaTitleLabel.setVisibility(mediaMetadata.extras.getString("title") != null && !Objects.equals(mediaMetadata.extras.getString("title"), "") ? View.VISIBLE : View.GONE);
            bind.playerHeaderLayout.playerHeaderMediaArtistLabel.setVisibility(mediaMetadata.extras.getString("artist") != null && !Objects.equals(mediaMetadata.extras.getString("artist"), "") ? View.VISIBLE : View.GONE);
        }
    }

    private void setMediaControllerUI(MediaBrowser mediaBrowser) {
        if (mediaBrowser.getMediaMetadata().extras != null) {
            switch (mediaBrowser.getMediaMetadata().extras.getString("type", Constants.MEDIA_TYPE_MUSIC)) {
                case Constants.MEDIA_TYPE_PODCAST:
                    bind.playerHeaderLayout.playerHeaderFastForwardMediaButton.setVisibility(View.VISIBLE);
                    bind.playerHeaderLayout.playerHeaderRewindMediaButton.setVisibility(View.VISIBLE);
                    bind.playerHeaderLayout.playerHeaderNextMediaButton.setVisibility(View.GONE);
                    bind.playerHeaderLayout.playerHeaderPrevMediaButton.setVisibility(View.GONE);
                    break;
                case Constants.MEDIA_TYPE_MUSIC:
                default:
                    bind.playerHeaderLayout.playerHeaderFastForwardMediaButton.setVisibility(View.GONE);
                    bind.playerHeaderLayout.playerHeaderRewindMediaButton.setVisibility(View.GONE);
                    bind.playerHeaderLayout.playerHeaderNextMediaButton.setVisibility(View.VISIBLE);
                    bind.playerHeaderLayout.playerHeaderPrevMediaButton.setVisibility(View.VISIBLE);
                    break;
            }
        }
    }

    private void setContentDuration(long duration) {
        bind.playerHeaderLayout.playerHeaderSeekBar.setMax((int) (duration / 1000));
    }

    private void setProgress(MediaBrowser mediaBrowser) {
        if (bind != null)
            bind.playerHeaderLayout.playerHeaderSeekBar.setProgress((int) (mediaBrowser.getCurrentPosition() / 1000), true);
    }

    private void setPlayingState(boolean isPlaying) {
        bind.playerHeaderLayout.playerHeaderButton.setChecked(isPlaying);
        runProgressBarHandler(isPlaying);
    }

    private void setHeaderMediaController() {
        bind.playerHeaderLayout.playerHeaderButton.setOnClickListener(view -> bind.getRoot().findViewById(R.id.exo_play_pause).performClick());
        bind.playerHeaderLayout.playerHeaderPrevMediaButton.setOnClickListener(view -> bind.getRoot().findViewById(R.id.exo_prev).performClick());
        bind.playerHeaderLayout.playerHeaderNextMediaButton.setOnClickListener(view -> bind.getRoot().findViewById(R.id.exo_next).performClick());
        bind.playerHeaderLayout.playerHeaderRewindMediaButton.setOnClickListener(view -> bind.getRoot().findViewById(R.id.exo_rew).performClick());
        bind.playerHeaderLayout.playerHeaderFastForwardMediaButton.setOnClickListener(view -> bind.getRoot().findViewById(R.id.exo_ffwd).performClick());
    }

    private void setHeaderNavigationButtonsState(boolean hasPrev, boolean hasNext) {
        bind.playerHeaderLayout.playerHeaderPrevMediaButton.setEnabled(hasPrev);
        bind.playerHeaderLayout.playerHeaderPrevMediaButton.setAlpha(hasPrev ? 1.0f : 0.35f);
        bind.playerHeaderLayout.playerHeaderNextMediaButton.setEnabled(hasNext);
        bind.playerHeaderLayout.playerHeaderNextMediaButton.setAlpha(hasNext ? 1.0f : 0.35f);
    }

    public View getPlayerHeader() {
        return bind != null ? bind.playerHeaderLayout.getRoot() : null;
    }

    public View getPlayerBody() {
        return bind != null ? bind.playerBodyLayout.getRoot() : null;
    }

    public void goBackToFirstPage() {
        bind.playerBodyLayout.playerBodyBottomSheetViewPager.setCurrentItem(0, false);
        goToControllerPage();
    }

    public void goToControllerPage() {
        PlayerControllerVerticalPager playerControllerVerticalPager = (PlayerControllerVerticalPager) bind.playerBodyLayout.playerBodyBottomSheetViewPager.getAdapter();
        if (playerControllerVerticalPager != null) {
            PlayerControllerFragment playerControllerFragment = (PlayerControllerFragment) playerControllerVerticalPager.getRegisteredFragment(0);
            if (playerControllerFragment != null) {
                playerControllerFragment.goToControllerPage();
            }
        }
    }

    public void goToLyricsPage() {
        PlayerControllerVerticalPager playerControllerVerticalPager = (PlayerControllerVerticalPager) bind.playerBodyLayout.playerBodyBottomSheetViewPager.getAdapter();
        if (playerControllerVerticalPager != null) {
            PlayerControllerFragment playerControllerFragment = (PlayerControllerFragment) playerControllerVerticalPager.getRegisteredFragment(0);
            if (playerControllerFragment != null) {
                playerControllerFragment.goToLyricsPage();
            }
        }
    }

    public void goToQueuePage() {
        bind.playerBodyLayout.playerBodyBottomSheetViewPager.setCurrentItem(1, true);
    }

    public void setPlayerControllerVerticalPagerDraggableState(Boolean isDraggable) {
        ViewPager2 playerControllerVerticalPager = (ViewPager2) bind.playerBodyLayout.playerBodyBottomSheetViewPager;
        playerControllerVerticalPager.setUserInputEnabled(isDraggable);
    }

    private void defineProgressBarHandler(MediaBrowser mediaBrowser) {
        stopProgressBarHandler();
        progressBarHandler = new Handler(android.os.Looper.getMainLooper());
        progressBarRunnable = () -> {
            if (bind != null && progressBarHandler != null) {
                setProgress(mediaBrowser);
                progressBarHandler.postDelayed(progressBarRunnable, 1000);
            }
        };
    }

    private void runProgressBarHandler(boolean isPlaying) {
        if (progressBarHandler == null || progressBarRunnable == null) return;
        progressBarHandler.removeCallbacks(progressBarRunnable);
        if (isPlaying) {
            progressBarHandler.postDelayed(progressBarRunnable, 1000);
        }
    }

    private void setHeaderBookmarksButton() {
        if (Preferences.isSyncronizationEnabled()) {
            androidx.lifecycle.LiveData<PlayQueue> playQueueLiveData = playerBottomSheetViewModel.getPlayQueue();
            playQueueLiveData.observe(getViewLifecycleOwner(), new Observer<PlayQueue>() {
                @Override
                public void onChanged(PlayQueue playQueue) {
                    playQueueLiveData.removeObserver(this);

                    if (bind == null) return;

                    if (playQueue != null && playQueue.getEntries() != null && !playQueue.getEntries().isEmpty()) {
                        int index = IntStream.range(0, playQueue.getEntries().size()).filter(ix -> playQueue.getEntries().get(ix).getId().equals(playQueue.getCurrent())).findFirst().orElse(-1);

                        if (index != -1) {
                            bind.playerHeaderLayout.playerHeaderBookmarkMediaButton.setVisibility(View.VISIBLE);
                            bind.playerHeaderLayout.playerHeaderBookmarkMediaButton.setOnClickListener(v -> {
                                MediaManager.startQueue(mediaBrowserListenableFuture, playQueue.getEntries(), index);
                                bind.playerHeaderLayout.playerHeaderBookmarkMediaButton.setVisibility(View.GONE);
                            });
                        }
                    } else {
                        bind.playerHeaderLayout.playerHeaderBookmarkMediaButton.setVisibility(View.GONE);
                        bind.playerHeaderLayout.playerHeaderBookmarkMediaButton.setOnClickListener(null);
                    }
                }
            });

            bind.playerHeaderLayout.playerHeaderBookmarkMediaButton.setOnLongClickListener(v -> {
                bind.playerHeaderLayout.playerHeaderBookmarkMediaButton.setVisibility(View.GONE);
                return true;
            });

            new Handler().postDelayed(() -> {
                if (bind != null)
                    bind.playerHeaderLayout.playerHeaderBookmarkMediaButton.setVisibility(View.GONE);
            }, Preferences.getSyncCountdownTimer() * 1000L);
        }
    }
}
