package com.cappielloantonio.tempo.ui.fragment;

import android.content.ComponentName;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;

import androidx.annotation.NonNull;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.util.RepeatModeUtil;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.offline.Download;
import androidx.media3.exoplayer.offline.DownloadManager;
import androidx.media3.session.MediaBrowser;
import androidx.media3.session.SessionToken;
import androidx.navigation.fragment.NavHostFragment;
import androidx.viewpager2.widget.ViewPager2;

import com.cappielloantonio.tempo.R;
import com.cappielloantonio.tempo.databinding.InnerFragmentPlayerControllerBinding;
import com.cappielloantonio.tempo.service.MediaManager;
import com.cappielloantonio.tempo.service.MediaService;
import com.cappielloantonio.tempo.subsonic.models.Child;
import com.cappielloantonio.tempo.ui.activity.MainActivity;
import com.cappielloantonio.tempo.ui.dialog.PlaylistChooserDialog;
import com.cappielloantonio.tempo.ui.dialog.RatingDialog;
import com.cappielloantonio.tempo.ui.dialog.TrackInfoDialog;
import com.cappielloantonio.tempo.ui.fragment.pager.PlayerControllerHorizontalPager;
import com.cappielloantonio.tempo.util.Constants;
import com.cappielloantonio.tempo.util.DownloadUtil;
import com.cappielloantonio.tempo.util.MappingUtil;
import com.cappielloantonio.tempo.util.MusicUtil;
import com.cappielloantonio.tempo.util.Preferences;
import com.cappielloantonio.tempo.viewmodel.PlayerBottomSheetViewModel;
import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.elevation.SurfaceColors;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import java.util.Objects;

@UnstableApi
public class PlayerControllerFragment extends Fragment {
    private static final String TAG = "PlayerCoverFragment";

    private InnerFragmentPlayerControllerBinding bind;
    private ViewPager2 playerMediaCoverViewPager;
    private ToggleButton buttonFavorite;
    private TextView playerMediaTitleLabel;
    private TextView playerArtistNameLabel;
    private Button playbackSpeedButton;
    private ToggleButton skipSilenceToggleButton;
    private Chip playerMediaExtension;
    private TextView playerMediaBitrate;
    private ConstraintLayout playerQuickActionView;
    private ImageButton playerOpenQueueButton;
    private ImageButton playerTrackInfo;
    private View playerDownloadContainer;
    private ImageButton playerDownloadButton;
    private CircularProgressIndicator playerDownloadProgress;
    private androidx.constraintlayout.widget.Guideline coverLyricsGuideline;
    private View[] transportControls;
    private android.animation.ValueAnimator guidelineAnimator;
    private boolean isLyricsMode = false;
    private Child currentSong;
    private final Handler downloadProgressHandler = new Handler(Looper.getMainLooper());
    private final Runnable downloadProgressRunnable = new Runnable() {
        @Override
        public void run() {
            if (updateTrackDownloadUi()) {
                downloadProgressHandler.postDelayed(this, 350);
            }
        }
    };

    private MainActivity activity;
    private PlayerBottomSheetViewModel playerBottomSheetViewModel;
    private ListenableFuture<MediaBrowser> mediaBrowserListenableFuture;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        activity = (MainActivity) getActivity();

        bind = InnerFragmentPlayerControllerBinding.inflate(inflater, container, false);
        View view = bind.getRoot();

        playerBottomSheetViewModel = new ViewModelProvider(requireActivity()).get(PlayerBottomSheetViewModel.class);

        init();
        initQuickActionView();
        initTrackDownloadButton();
        initCoverLyricsSlideView();
        initMediaListenable();
        initMediaLabelButton();
        initArtistLabelButton();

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
        downloadProgressHandler.removeCallbacks(downloadProgressRunnable);
        releaseBrowser();
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        downloadProgressHandler.removeCallbacks(downloadProgressRunnable);
        if (guidelineAnimator != null) {
            guidelineAnimator.cancel();
            guidelineAnimator = null;
        }
        super.onDestroyView();
        bind = null;
    }

    private void init() {
        playerMediaCoverViewPager = bind.getRoot().findViewById(R.id.player_media_cover_view_pager);
        buttonFavorite = bind.getRoot().findViewById(R.id.button_favorite);
        playerMediaTitleLabel = bind.getRoot().findViewById(R.id.player_media_title_label);
        playerArtistNameLabel = bind.getRoot().findViewById(R.id.player_artist_name_label);
        playbackSpeedButton = bind.getRoot().findViewById(R.id.player_playback_speed_button);
        skipSilenceToggleButton = bind.getRoot().findViewById(R.id.player_skip_silence_toggle_button);
        playerMediaExtension = bind.getRoot().findViewById(R.id.player_media_extension);
        playerMediaBitrate = bind.getRoot().findViewById(R.id.player_media_bitrate);
        playerQuickActionView = bind.getRoot().findViewById(R.id.player_quick_action_view);
        playerOpenQueueButton = bind.getRoot().findViewById(R.id.player_open_queue_button);
        playerTrackInfo = bind.getRoot().findViewById(R.id.player_info_track);
        playerDownloadContainer = bind.getRoot().findViewById(R.id.player_download_container);
        playerDownloadButton = bind.getRoot().findViewById(R.id.player_download_button);
        playerDownloadProgress = bind.getRoot().findViewById(R.id.player_download_progress);
        coverLyricsGuideline = bind.getRoot().findViewById(R.id.guideline);
        transportControls = new View[]{
                playbackSpeedButton,
                bind.getRoot().findViewById(R.id.exo_shuffle),
                bind.getRoot().findViewById(R.id.exo_rew),
                bind.getRoot().findViewById(R.id.exo_prev),
                bind.getRoot().findViewById(R.id.exo_play_pause),
                bind.getRoot().findViewById(R.id.exo_next),
                bind.getRoot().findViewById(R.id.exo_ffwd),
                bind.getRoot().findViewById(R.id.exo_repeat_toggle),
                skipSilenceToggleButton,
                playerQuickActionView
        };
    }

    private void initQuickActionView() {
        playerOpenQueueButton.setOnClickListener(view -> {
            PlayerBottomSheetFragment playerBottomSheetFragment = (PlayerBottomSheetFragment) requireActivity().getSupportFragmentManager().findFragmentByTag("PlayerBottomSheet");
            if (playerBottomSheetFragment != null) {
                playerBottomSheetFragment.goToQueuePage();
            }
        });
    }

    private void initTrackDownloadButton() {
        playerBottomSheetViewModel.getLiveMedia().observe(getViewLifecycleOwner(), song -> {
            currentSong = song;
            downloadProgressHandler.removeCallbacks(downloadProgressRunnable);
            if (updateTrackDownloadUi()) {
                downloadProgressHandler.postDelayed(downloadProgressRunnable, 350);
            }
        });

        playerDownloadButton.setOnClickListener(v -> {
            if (currentSong == null || getContext() == null) return;
            if (DownloadUtil.getDownloadTracker(requireContext()).isDownloaded(currentSong.getId())) {
                Toast.makeText(requireContext(), R.string.song_bottom_sheet_download, Toast.LENGTH_SHORT).show();
                return;
            }
            DownloadUtil.getDownloadTracker(requireContext()).download(
                    MappingUtil.mapDownload(currentSong),
                    new com.cappielloantonio.tempo.model.Download(currentSong)
            );
            playerDownloadProgress.setVisibility(View.VISIBLE);
            playerDownloadProgress.setIndeterminate(true);
            downloadProgressHandler.removeCallbacks(downloadProgressRunnable);
            downloadProgressHandler.postDelayed(downloadProgressRunnable, 250);
        });
    }

    private boolean updateTrackDownloadUi() {
        if (bind == null || getContext() == null || currentSong == null) return false;
        String id = currentSong.getId();
        Download active = null;
        try {
            DownloadManager dm = DownloadUtil.getDownloadManager(requireContext());
            for (Download d : dm.getCurrentDownloads()) {
                if (id.equals(d.request.id)) {
                    active = d;
                    break;
                }
            }
            if (active == null) {
                active = dm.getDownloadIndex().getDownload(id);
            }
        } catch (Exception ignored) {
        }

        int primaryColor = MaterialColors.getColor(playerDownloadButton, com.google.android.material.R.attr.colorPrimary);
        int normalColor = MaterialColors.getColor(playerDownloadButton, com.google.android.material.R.attr.colorOnSurfaceVariant);

        if (active != null && (active.state == Download.STATE_DOWNLOADING || active.state == Download.STATE_QUEUED)) {
            playerDownloadButton.setImageResource(R.drawable.ic_download);
            playerDownloadButton.setImageTintList(ColorStateList.valueOf(primaryColor));
            playerDownloadProgress.setVisibility(View.VISIBLE);
            float pct = active.getPercentDownloaded();
            if (pct >= 0f) {
                playerDownloadProgress.setIndeterminate(false);
                playerDownloadProgress.setProgressCompat((int) pct, true);
            } else {
                playerDownloadProgress.setIndeterminate(true);
            }
            return true;
        } else if ((active != null && active.state == Download.STATE_COMPLETED)
                || DownloadUtil.getDownloadTracker(requireContext()).isDownloaded(id)) {
            playerDownloadProgress.setVisibility(View.GONE);
            playerDownloadButton.setImageResource(R.drawable.ic_check_circle);
            playerDownloadButton.setImageTintList(ColorStateList.valueOf(primaryColor));
            return false;
        } else {
            playerDownloadProgress.setVisibility(View.GONE);
            playerDownloadButton.setImageResource(R.drawable.ic_download);
            playerDownloadButton.setImageTintList(ColorStateList.valueOf(normalColor));
            return false;
        }
    }

    private void initializeBrowser() {
        mediaBrowserListenableFuture = new MediaBrowser.Builder(requireContext(), new SessionToken(requireContext(), new ComponentName(requireContext(), MediaService.class))).buildAsync();
    }

    private void releaseBrowser() {
        MediaBrowser.releaseFuture(mediaBrowserListenableFuture);
    }

    private void bindMediaController() {
        mediaBrowserListenableFuture.addListener(() -> {
            try {
                MediaBrowser mediaBrowser = mediaBrowserListenableFuture.get();

                bind.nowPlayingMediaControllerView.setPlayer(mediaBrowser);

                setMediaControllerListener(mediaBrowser);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, MoreExecutors.directExecutor());
    }

    private void setMediaControllerListener(MediaBrowser mediaBrowser) {
        setMediaControllerUI(mediaBrowser);
        setMetadata(mediaBrowser.getMediaMetadata());
        setMediaInfo(mediaBrowser.getMediaMetadata());

        mediaBrowser.addListener(new Player.Listener() {
            @Override
            public void onMediaMetadataChanged(@NonNull MediaMetadata mediaMetadata) {
                setMediaControllerUI(mediaBrowser);
                setMetadata(mediaMetadata);
                setMediaInfo(mediaMetadata);
            }
        });
    }

    private void setMetadata(MediaMetadata mediaMetadata) {
        playerMediaTitleLabel.setText(String.valueOf(mediaMetadata.title));
        playerArtistNameLabel.setText(String.valueOf(mediaMetadata.artist));

        playerMediaTitleLabel.setSelected(true);
        playerArtistNameLabel.setSelected(true);

        playerMediaTitleLabel.setVisibility(mediaMetadata.title != null && !Objects.equals(mediaMetadata.title, "") ? View.VISIBLE : View.GONE);
        playerArtistNameLabel.setVisibility(mediaMetadata.artist != null && !Objects.equals(mediaMetadata.artist, "") ? View.VISIBLE : View.GONE);
    }

    private void setMediaInfo(MediaMetadata mediaMetadata) {
        if (mediaMetadata.extras != null) {
            String extension = mediaMetadata.extras.getString("suffix", "Unknown format");
            String bitrate = mediaMetadata.extras.getInt("bitrate", 0) != 0 ? mediaMetadata.extras.getInt("bitrate", 0) + "kbps" : "Original";

            playerMediaExtension.setText(extension);

            if (bitrate.equals("Original")) {
                playerMediaBitrate.setVisibility(View.GONE);
            } else {
                playerMediaBitrate.setVisibility(View.VISIBLE);
                playerMediaBitrate.setText(bitrate);
            }
        }

        boolean isTranscodingExtension = !MusicUtil.getTranscodingFormatPreference().equals("raw");
        boolean isTranscodingBitrate = !MusicUtil.getBitratePreference().equals("0");

        if (isTranscodingExtension || isTranscodingBitrate) {
            playerMediaExtension.setText("Transcoding");
            playerMediaBitrate.setText("requested");
        }

        playerTrackInfo.setOnClickListener(view -> showTrackOptionsMenu(view, mediaMetadata));
    }

    private void showTrackOptionsMenu(@NonNull View anchor, @NonNull MediaMetadata mediaMetadata) {
        if (getContext() == null || activity == null) return;

        PopupMenu popup = new PopupMenu(requireContext(), anchor);
        final int MENU_ADD_TO_PLAYLIST = 1;
        final int MENU_TRACK_INFO = 2;
        final int MENU_INSTANT_MIX = 3;
        final int MENU_SAVE_QUEUE = 4;

        if (currentSong != null) {
            popup.getMenu().add(0, MENU_ADD_TO_PLAYLIST, 0, R.string.song_bottom_sheet_add_to_playlist);
        }
        popup.getMenu().add(0, MENU_TRACK_INFO, 1, R.string.track_info_dialog_title);
        if (currentSong != null) {
            popup.getMenu().add(0, MENU_INSTANT_MIX, 2, R.string.song_bottom_sheet_instant_mix);
        }
        if (Preferences.isSyncronizationEnabled()) {
            popup.getMenu().add(0, MENU_SAVE_QUEUE, 3, R.string.settings_queue_syncing_title);
        }

        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == MENU_ADD_TO_PLAYLIST && currentSong != null) {
                Bundle bundle = new Bundle();
                bundle.putParcelable(Constants.TRACK_OBJECT, currentSong);

                PlaylistChooserDialog dialog = new PlaylistChooserDialog();
                dialog.setArguments(bundle);
                dialog.show(activity.getSupportFragmentManager(), null);
                return true;
            } else if (id == MENU_TRACK_INFO) {
                TrackInfoDialog dialog = new TrackInfoDialog(mediaMetadata);
                dialog.show(activity.getSupportFragmentManager(), null);
                return true;
            } else if (id == MENU_INSTANT_MIX && currentSong != null) {
                playerBottomSheetViewModel.getMediaInstantMix(getViewLifecycleOwner(), currentSong).observe(getViewLifecycleOwner(), media -> {
                    if (media != null && !media.isEmpty()) {
                        MediaManager.enqueue(mediaBrowserListenableFuture, media, true);
                    }
                });
                return true;
            } else if (id == MENU_SAVE_QUEUE) {
                if (playerBottomSheetViewModel.savePlayQueue()) {
                    Toast.makeText(requireContext(), "OK", Toast.LENGTH_SHORT).show();
                }
                return true;
            }
            return false;
        });

        popup.show();
    }

    private void setMediaControllerUI(MediaBrowser mediaBrowser) {
        initPlaybackSpeedButton(mediaBrowser);

        if (mediaBrowser.getMediaMetadata().extras != null) {
            switch (mediaBrowser.getMediaMetadata().extras.getString("type", Constants.MEDIA_TYPE_MUSIC)) {
                case Constants.MEDIA_TYPE_PODCAST:
                    bind.getRoot().setShowShuffleButton(false);
                    bind.getRoot().setShowRewindButton(true);
                    bind.getRoot().setShowPreviousButton(false);
                    bind.getRoot().setShowNextButton(false);
                    bind.getRoot().setShowFastForwardButton(true);
                    bind.getRoot().setRepeatToggleModes(RepeatModeUtil.REPEAT_TOGGLE_MODE_NONE);
                    bind.getRoot().findViewById(R.id.player_playback_speed_button).setVisibility(View.VISIBLE);
                    bind.getRoot().findViewById(R.id.player_skip_silence_toggle_button).setVisibility(View.VISIBLE);
                    bind.getRoot().findViewById(R.id.button_favorite).setVisibility(View.GONE);
                    setPlaybackParameters(mediaBrowser);
                    break;
                case Constants.MEDIA_TYPE_RADIO:
                    bind.getRoot().setShowShuffleButton(false);
                    bind.getRoot().setShowRewindButton(false);
                    bind.getRoot().setShowPreviousButton(false);
                    bind.getRoot().setShowNextButton(false);
                    bind.getRoot().setShowFastForwardButton(false);
                    bind.getRoot().setRepeatToggleModes(RepeatModeUtil.REPEAT_TOGGLE_MODE_NONE);
                    bind.getRoot().findViewById(R.id.player_playback_speed_button).setVisibility(View.GONE);
                    bind.getRoot().findViewById(R.id.player_skip_silence_toggle_button).setVisibility(View.GONE);
                    bind.getRoot().findViewById(R.id.button_favorite).setVisibility(View.GONE);
                    setPlaybackParameters(mediaBrowser);
                    break;
                case Constants.MEDIA_TYPE_MUSIC:
                default:
                    bind.getRoot().setShowShuffleButton(true);
                    bind.getRoot().setShowRewindButton(false);
                    bind.getRoot().setShowPreviousButton(true);
                    bind.getRoot().setShowNextButton(true);
                    bind.getRoot().setShowFastForwardButton(false);
                    bind.getRoot().setRepeatToggleModes(RepeatModeUtil.REPEAT_TOGGLE_MODE_ALL | RepeatModeUtil.REPEAT_TOGGLE_MODE_ONE);
                    bind.getRoot().findViewById(R.id.player_playback_speed_button).setVisibility(View.GONE);
                    bind.getRoot().findViewById(R.id.player_skip_silence_toggle_button).setVisibility(View.GONE);
                    bind.getRoot().findViewById(R.id.button_favorite).setVisibility(View.VISIBLE);
                    resetPlaybackParameters(mediaBrowser);
                    break;
            }
        }
    }

    private void initCoverLyricsSlideView() {
        playerMediaCoverViewPager.setOrientation(ViewPager2.ORIENTATION_HORIZONTAL);
        playerMediaCoverViewPager.setAdapter(new PlayerControllerHorizontalPager(this));
        playerMediaCoverViewPager.setOffscreenPageLimit(1);
        playerMediaCoverViewPager.setUserInputEnabled(true);

        TextView tabTrack = bind.getRoot().findViewById(R.id.player_tab_track);
        TextView tabLyrics = bind.getRoot().findViewById(R.id.player_tab_lyrics);

        Runnable updateTabs = () -> {
            if (tabTrack == null || tabLyrics == null || getContext() == null) return;
            boolean isLyrics = playerMediaCoverViewPager.getCurrentItem() == 1;
            int activeText = com.google.android.material.color.MaterialColors.getColor(tabTrack, com.google.android.material.R.attr.colorOnSecondaryContainer);
            int inactiveText = com.google.android.material.color.MaterialColors.getColor(tabTrack, com.google.android.material.R.attr.colorOnSurfaceVariant);

            tabTrack.setBackgroundResource(isLyrics ? 0 : R.drawable.bg_m3_tab_pill);
            tabTrack.setTextColor(isLyrics ? inactiveText : activeText);
            tabLyrics.setBackgroundResource(isLyrics ? R.drawable.bg_m3_tab_pill : 0);
            tabLyrics.setTextColor(isLyrics ? activeText : inactiveText);
        };

        if (tabTrack != null) {
            tabTrack.setOnClickListener(v -> playerMediaCoverViewPager.setCurrentItem(0, true));
        }
        if (tabLyrics != null) {
            tabLyrics.setOnClickListener(v -> playerMediaCoverViewPager.setCurrentItem(1, true));
        }
        updateTabs.run();

        playerMediaCoverViewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                updateTabs.run();
                setLyricsModeUi(position == 1, true);

                PlayerBottomSheetFragment playerBottomSheetFragment = (PlayerBottomSheetFragment) requireActivity().getSupportFragmentManager().findFragmentByTag("PlayerBottomSheet");

                if (position == 0 || position == 1) {
                    activity.setBottomSheetDraggableState(true);

                    if (playerBottomSheetFragment != null) {
                        playerBottomSheetFragment.setPlayerControllerVerticalPagerDraggableState(true);
                    }
                }
            }
        });
    }

    private void setLyricsModeUi(boolean lyricsMode, boolean animate) {
        if (bind == null || getContext() == null) return;
        if (isLyricsMode == lyricsMode && animate) return;
        isLyricsMode = lyricsMode;

        float targetPercent = lyricsMode ? 0.77f : 0.575f;
        float slideY = lyricsMode ? (180f * getResources().getDisplayMetrics().density) : 0f;
        float targetAlpha = lyricsMode ? 0f : 1f;

        if (coverLyricsGuideline != null) {
            if (guidelineAnimator != null) {
                guidelineAnimator.cancel();
            }
            ConstraintLayout.LayoutParams lp = (ConstraintLayout.LayoutParams) coverLyricsGuideline.getLayoutParams();
            if (animate) {
                guidelineAnimator = android.animation.ValueAnimator.ofFloat(lp.guidePercent, targetPercent);
                guidelineAnimator.setDuration(260);
                guidelineAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
                guidelineAnimator.addUpdateListener(anim -> {
                    if (coverLyricsGuideline == null) return;
                    ConstraintLayout.LayoutParams params = (ConstraintLayout.LayoutParams) coverLyricsGuideline.getLayoutParams();
                    params.guidePercent = (float) anim.getAnimatedValue();
                    coverLyricsGuideline.setLayoutParams(params);
                });
                guidelineAnimator.start();
            } else {
                lp.guidePercent = targetPercent;
                coverLyricsGuideline.setLayoutParams(lp);
            }
        }

        if (transportControls != null) {
            for (View control : transportControls) {
                if (control == null) continue;
                control.animate().cancel();
                control.setClickable(!lyricsMode);
                if (animate) {
                    control.animate()
                            .translationY(slideY)
                            .alpha(targetAlpha)
                            .setDuration(240)
                            .setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f))
                            .start();
                } else {
                    control.setTranslationY(slideY);
                    control.setAlpha(targetAlpha);
                }
            }
        }
    }

    private void initMediaListenable() {
        playerBottomSheetViewModel.getLiveMedia().observe(getViewLifecycleOwner(), media -> {
            if (media != null) {
                buttonFavorite.setChecked(media.getStarred() != null);
                buttonFavorite.setOnClickListener(v -> playerBottomSheetViewModel.setFavorite(requireContext(), media));
                buttonFavorite.setOnLongClickListener(v -> {
                    Bundle bundle = new Bundle();
                    bundle.putParcelable(Constants.TRACK_OBJECT, media);

                    RatingDialog dialog = new RatingDialog();
                    dialog.setArguments(bundle);
                    dialog.show(requireActivity().getSupportFragmentManager(), null);

                    return true;
                });

                if (getActivity() != null) {
                    playerBottomSheetViewModel.refreshMediaInfo(requireActivity(), media);
                }
            }
        });
    }

    private void initMediaLabelButton() {
        playerBottomSheetViewModel.getLiveAlbum().observe(getViewLifecycleOwner(), album -> {
            if (album != null) {
                playerMediaTitleLabel.setOnClickListener(view -> {
                    Bundle bundle = new Bundle();
                    bundle.putParcelable(Constants.ALBUM_OBJECT, album);
                    NavHostFragment.findNavController(this).navigate(R.id.albumPageFragment, bundle);
                    activity.collapseBottomSheetDelayed();
                });
            }
        });
    }

    private void initArtistLabelButton() {
        playerBottomSheetViewModel.getLiveArtist().observe(getViewLifecycleOwner(), artist -> {
            if (artist != null) {
                playerArtistNameLabel.setOnClickListener(view -> {
                    Bundle bundle = new Bundle();
                    bundle.putParcelable(Constants.ARTIST_OBJECT, artist);
                    NavHostFragment.findNavController(this).navigate(R.id.artistPageFragment, bundle);
                    activity.collapseBottomSheetDelayed();
                });
            }
        });
    }

    private void initPlaybackSpeedButton(MediaBrowser mediaBrowser) {
        playbackSpeedButton.setOnClickListener(view -> {
            float currentSpeed = Preferences.getPlaybackSpeed();

            if (currentSpeed == Constants.MEDIA_PLAYBACK_SPEED_080) {
                mediaBrowser.setPlaybackParameters(new PlaybackParameters(Constants.MEDIA_PLAYBACK_SPEED_100));
                playbackSpeedButton.setText(getString(R.string.player_playback_speed, Constants.MEDIA_PLAYBACK_SPEED_100));
                Preferences.setPlaybackSpeed(Constants.MEDIA_PLAYBACK_SPEED_100);
            } else if (currentSpeed == Constants.MEDIA_PLAYBACK_SPEED_100) {
                mediaBrowser.setPlaybackParameters(new PlaybackParameters(Constants.MEDIA_PLAYBACK_SPEED_125));
                playbackSpeedButton.setText(getString(R.string.player_playback_speed, Constants.MEDIA_PLAYBACK_SPEED_125));
                Preferences.setPlaybackSpeed(Constants.MEDIA_PLAYBACK_SPEED_125);
            } else if (currentSpeed == Constants.MEDIA_PLAYBACK_SPEED_125) {
                mediaBrowser.setPlaybackParameters(new PlaybackParameters(Constants.MEDIA_PLAYBACK_SPEED_150));
                playbackSpeedButton.setText(getString(R.string.player_playback_speed, Constants.MEDIA_PLAYBACK_SPEED_150));
                Preferences.setPlaybackSpeed(Constants.MEDIA_PLAYBACK_SPEED_150);
            } else if (currentSpeed == Constants.MEDIA_PLAYBACK_SPEED_150) {
                mediaBrowser.setPlaybackParameters(new PlaybackParameters(Constants.MEDIA_PLAYBACK_SPEED_175));
                playbackSpeedButton.setText(getString(R.string.player_playback_speed, Constants.MEDIA_PLAYBACK_SPEED_175));
                Preferences.setPlaybackSpeed(Constants.MEDIA_PLAYBACK_SPEED_175);
            } else if (currentSpeed == Constants.MEDIA_PLAYBACK_SPEED_175) {
                mediaBrowser.setPlaybackParameters(new PlaybackParameters(Constants.MEDIA_PLAYBACK_SPEED_200));
                playbackSpeedButton.setText(getString(R.string.player_playback_speed, Constants.MEDIA_PLAYBACK_SPEED_200));
                Preferences.setPlaybackSpeed(Constants.MEDIA_PLAYBACK_SPEED_200);
            } else if (currentSpeed == Constants.MEDIA_PLAYBACK_SPEED_200) {
                mediaBrowser.setPlaybackParameters(new PlaybackParameters(Constants.MEDIA_PLAYBACK_SPEED_080));
                playbackSpeedButton.setText(getString(R.string.player_playback_speed, Constants.MEDIA_PLAYBACK_SPEED_080));
                Preferences.setPlaybackSpeed(Constants.MEDIA_PLAYBACK_SPEED_080);
            }
        });

        skipSilenceToggleButton.setOnClickListener(view -> {
            Preferences.setSkipSilenceMode(skipSilenceToggleButton.isChecked());
        });
    }

    public void goToControllerPage() {
        playerMediaCoverViewPager.setCurrentItem(0, false);
    }

    public void goToLyricsPage() {
        playerMediaCoverViewPager.setCurrentItem(1, true);
    }

    private void setPlaybackParameters(MediaBrowser mediaBrowser) {
        Button playbackSpeedButton = bind.getRoot().findViewById(R.id.player_playback_speed_button);
        float currentSpeed = Preferences.getPlaybackSpeed();
        boolean skipSilence = Preferences.isSkipSilenceMode();

        mediaBrowser.setPlaybackParameters(new PlaybackParameters(currentSpeed));
        playbackSpeedButton.setText(getString(R.string.player_playback_speed, currentSpeed));

        // TODO Skippare il silenzio
        skipSilenceToggleButton.setChecked(skipSilence);
    }

    private void resetPlaybackParameters(MediaBrowser mediaBrowser) {
        mediaBrowser.setPlaybackParameters(new PlaybackParameters(Constants.MEDIA_PLAYBACK_SPEED_100));
        // TODO Resettare lo skip del silenzio
    }
}