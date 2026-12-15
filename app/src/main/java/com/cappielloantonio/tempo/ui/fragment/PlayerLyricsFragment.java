package com.cappielloantonio.tempo.ui.fragment;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.os.Bundle;
import android.os.Handler;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaBrowser;
import androidx.media3.session.SessionToken;

import com.cappielloantonio.tempo.R;
import com.cappielloantonio.tempo.databinding.InnerFragmentPlayerLyricsBinding;
import com.cappielloantonio.tempo.service.MediaService;
import com.cappielloantonio.tempo.subsonic.models.Line;
import com.cappielloantonio.tempo.subsonic.models.LyricsList;
import com.cappielloantonio.tempo.util.MusicUtil;
import com.cappielloantonio.tempo.viewmodel.PlayerBottomSheetViewModel;
import com.google.android.material.color.MaterialColors;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import java.util.List;


@OptIn(markerClass = UnstableApi.class)
public class PlayerLyricsFragment extends Fragment {
    private static final String TAG = "PlayerLyricsFragment";

    private InnerFragmentPlayerLyricsBinding bind;
    private PlayerBottomSheetViewModel playerBottomSheetViewModel;
    private ListenableFuture<MediaBrowser> mediaBrowserListenableFuture;
    private MediaBrowser mediaBrowser;
    private Handler syncLyricsHandler;
    private Runnable syncLyricsRunnable;
    private int lastHighlightedIndex = -1;
    private android.animation.ObjectAnimator scrollAnimator;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        bind = InnerFragmentPlayerLyricsBinding.inflate(inflater, container, false);
        View view = bind.getRoot();

        playerBottomSheetViewModel = new ViewModelProvider(requireActivity()).get(PlayerBottomSheetViewModel.class);

        initOverlay();

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        initPanelContent();
    }

    @Override
    public void onStart() {
        super.onStart();
        initializeBrowser();

    }

    @Override
    public void onResume() {
        super.onResume();
        bindMediaController();
    }

    @Override
    public void onPause() {
        super.onPause();
        releaseHandler();
    }

    @Override
    public void onStop() {
        releaseBrowser();
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        bind = null;
    }

    private void initOverlay() {
        bind.syncLyricsTapButton.setOnClickListener(view -> {
            playerBottomSheetViewModel.changeSyncLyricsState();
        });
    }

    private void initializeBrowser() {
        mediaBrowserListenableFuture = new MediaBrowser.Builder(requireContext(), new SessionToken(requireContext(), new ComponentName(requireContext(), MediaService.class))).buildAsync();
    }

    private void releaseHandler() {
        if (syncLyricsHandler != null) {
            syncLyricsHandler.removeCallbacks(syncLyricsRunnable);
            syncLyricsHandler = null;
        }
        if (scrollAnimator != null) {
            scrollAnimator.cancel();
            scrollAnimator = null;
        }
        lastHighlightedIndex = -1;
    }

    private void releaseBrowser() {
        MediaBrowser.releaseFuture(mediaBrowserListenableFuture);
    }

    private void bindMediaController() {
        mediaBrowserListenableFuture.addListener(() -> {
            try {
                mediaBrowser = mediaBrowserListenableFuture.get();
                defineProgressHandler();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, MoreExecutors.directExecutor());
    }

    private void initPanelContent() {
        playerBottomSheetViewModel.getLiveLyricsList().observe(getViewLifecycleOwner(), lyricsList -> {
            setPanelContent(playerBottomSheetViewModel.getLiveLyrics().getValue(), lyricsList);
        });
        playerBottomSheetViewModel.getLiveLyrics().observe(getViewLifecycleOwner(), lyrics -> {
            setPanelContent(lyrics, playerBottomSheetViewModel.getLiveLyricsList().getValue());
        });
    }

    private void setPanelContent(String lyrics, LyricsList lyricsList) {
        if (bind == null) return;
        lastHighlightedIndex = -1;
        if (scrollAnimator != null) {
            scrollAnimator.cancel();
        }
        bind.nowPlayingSongLyricsSrollView.scrollTo(0, 0);

        if (lyricsList != null && lyricsList.getStructuredLyrics() != null && !lyricsList.getStructuredLyrics().isEmpty()) {
            setSyncLirics(lyricsList);
            bind.nowPlayingSongLyricsTextView.setVisibility(View.VISIBLE);
            bind.emptyDescriptionImageView.setVisibility(View.GONE);
            bind.titleEmptyDescriptionLabel.setVisibility(View.GONE);
            bind.syncLyricsTapButton.setVisibility(View.VISIBLE);
        } else if (lyrics != null && !lyrics.trim().isEmpty()) {
            bind.nowPlayingSongLyricsTextView.setText(MusicUtil.getReadableLyrics(lyrics));
            bind.nowPlayingSongLyricsTextView.setVisibility(View.VISIBLE);
            bind.emptyDescriptionImageView.setVisibility(View.GONE);
            bind.titleEmptyDescriptionLabel.setVisibility(View.GONE);
            bind.syncLyricsTapButton.setVisibility(View.GONE);
        } else {
            bind.nowPlayingSongLyricsTextView.setVisibility(View.GONE);
            bind.emptyDescriptionImageView.setVisibility(View.VISIBLE);
            bind.titleEmptyDescriptionLabel.setVisibility(View.VISIBLE);
            bind.syncLyricsTapButton.setVisibility(View.GONE);
        }
    }

    @SuppressLint("DefaultLocale")
    private void setSyncLirics(LyricsList lyricsList) {
        if (lyricsList.getStructuredLyrics() != null && !lyricsList.getStructuredLyrics().isEmpty() && lyricsList.getStructuredLyrics().get(0).getLine() != null) {
            StringBuilder lyricsBuilder = new StringBuilder();
            List<Line> lines = lyricsList.getStructuredLyrics().get(0).getLine();

            if (lines != null) {
                for (Line line : lines) {
                    lyricsBuilder.append(line.getValue().trim()).append("\n");
                }
            }

            bind.nowPlayingSongLyricsTextView.setText(lyricsBuilder.toString());
        }
    }

    private void defineProgressHandler() {
        playerBottomSheetViewModel.getLiveLyricsList().observe(getViewLifecycleOwner(), lyricsList -> {
            if (lyricsList != null) {

                if (lyricsList.getStructuredLyrics() != null && lyricsList.getStructuredLyrics().get(0) != null && !lyricsList.getStructuredLyrics().get(0).getSynced()) {
                    releaseHandler();
                    return;
                }

                syncLyricsHandler = new Handler();
                syncLyricsRunnable = () -> {
                    if (syncLyricsHandler != null) {
                        if (bind != null) {
                            displaySyncedLyrics();
                        }

                        syncLyricsHandler.postDelayed(syncLyricsRunnable, 250);
                    }
                };

                syncLyricsHandler.postDelayed(syncLyricsRunnable, 250);
            } else {
                releaseHandler();
            }
        });
    }

    private void displaySyncedLyrics() {
        if (mediaBrowser == null || bind == null) return;
        LyricsList lyricsList = playerBottomSheetViewModel.getLiveLyricsList().getValue();
        int timestamp = (int) (mediaBrowser.getCurrentPosition());

        if (lyricsList != null && lyricsList.getStructuredLyrics() != null && !lyricsList.getStructuredLyrics().isEmpty() && lyricsList.getStructuredLyrics().get(0).getLine() != null) {
            List<Line> lines = lyricsList.getStructuredLyrics().get(0).getLine();
            if (lines == null || lines.isEmpty()) return;

            int activeIndex = -1;
            for (int i = 0; i < lines.size(); i++) {
                Line line = lines.get(i);
                if (line != null && line.getStart() != null && line.getStart() <= timestamp) {
                    activeIndex = i;
                } else {
                    break;
                }
            }

            // Only update text & animate scroll when the active line actually changes!
            if (activeIndex < 0 || activeIndex == lastHighlightedIndex) return;
            lastHighlightedIndex = activeIndex;

            StringBuilder lyricsBuilder = new StringBuilder();
            int startingPosition = 0;
            int endingPosition = 0;
            for (int i = 0; i < lines.size(); i++) {
                String text = lines.get(i).getValue().trim();
                if (i == activeIndex) {
                    startingPosition = lyricsBuilder.length();
                    endingPosition = startingPosition + text.length();
                }
                lyricsBuilder.append(text).append("\n");
            }

            String lyrics = lyricsBuilder.toString();
            Spannable spannableString = new SpannableString(lyrics);

            int activeColor = MaterialColors.getColor(bind.nowPlayingSongLyricsTextView, com.google.android.material.R.attr.colorOnSurface);
            int dimColor = requireContext().getResources().getColor(R.color.shadowsLyricsTextColor, null);

            spannableString.setSpan(new ForegroundColorSpan(dimColor), 0, lyrics.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (startingPosition >= 0 && startingPosition < endingPosition && endingPosition <= lyrics.length()) {
                spannableString.setSpan(new ForegroundColorSpan(activeColor), startingPosition, endingPosition, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }

            bind.nowPlayingSongLyricsTextView.setText(spannableString);

            if (playerBottomSheetViewModel.getSyncLyricsState()) {
                int targetY = computeSmoothScrollTarget(startingPosition, lines, lines.get(activeIndex));
                if (scrollAnimator != null) {
                    scrollAnimator.cancel();
                }
                scrollAnimator = android.animation.ObjectAnimator.ofInt(
                        bind.nowPlayingSongLyricsSrollView,
                        "scrollY",
                        bind.nowPlayingSongLyricsSrollView.getScrollY(),
                        Math.max(0, targetY)
                );
                scrollAnimator.setDuration(420);
                scrollAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f));
                scrollAnimator.start();
            }
        }
    }

    private int computeSmoothScrollTarget(int charOffset, List<Line> lines, Line toHighlight) {
        android.text.Layout layout = bind.nowPlayingSongLyricsTextView.getLayout();
        int scrollViewHeight = bind.nowPlayingSongLyricsSrollView.getHeight();
        if (layout != null && charOffset >= 0 && charOffset < layout.getText().length()) {
            int visualLine = layout.getLineForOffset(charOffset);
            int lineTop = layout.getLineTop(visualLine);
            int lineBottom = layout.getLineBottom(visualLine);
            int lineCenter = (lineTop + lineBottom) / 2;
            return Math.max(0, lineCenter - (scrollViewHeight / 2));
        }
        return getScroll(lines, toHighlight);
    }

    private int getStartPosition(List<Line> lines, Line toHighlight) {
        int start = 0;

        for (Line line : lines) {
            if (line != toHighlight) {
                start = start + line.getValue().trim().length() + 1;
            } else {
                break;
            }
        }

        return start;
    }

    private int getLineCount(List<Line> lines, Line toHighlight) {
        int start = 0;

        for (Line line : lines) {
            if (line != toHighlight) {
                bind.tempLyricsLineTextView.setText(line.getValue());
                start = start + bind.tempLyricsLineTextView.getLineCount();
            } else {
                break;
            }
        }

        return start;
    }

    private int getScroll(List<Line> lines, Line toHighlight) {
        int lineHeight = bind.nowPlayingSongLyricsTextView.getLineHeight();
        int lineCount = getLineCount(lines, toHighlight);
        int scrollViewHeight = bind.nowPlayingSongLyricsSrollView.getHeight();

        return lineHeight * lineCount < scrollViewHeight / 2 ? 0 : lineHeight * lineCount - scrollViewHeight / 2 + lineHeight;
    }
}