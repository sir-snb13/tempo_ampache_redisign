package com.cappielloantonio.tempo.ui.fragment;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.os.Bundle;
import android.os.Handler;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import android.view.GestureDetector;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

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
import com.cappielloantonio.tempo.subsonic.models.StructuredLyrics;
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
    private int[] lineStartOffsets;
    private int[] lineEndOffsets;
    private boolean isUserTouchingLyrics = false;
    private long resumeAutoScrollAtMs = 0L;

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
        if (bind != null) {
            bind.nowPlayingSongLyricsTextView.setOnTouchListener(null);
            bind.nowPlayingSongLyricsSrollView.setOnTouchListener(null);
        }
        releaseHandler();
        lineStartOffsets = null;
        lineEndOffsets = null;
        super.onDestroyView();
        bind = null;
    }

    private void initOverlay() {
        bind.syncLyricsTapButton.setVisibility(View.GONE);
        initLyricsTapToSeek();
    }

    @SuppressLint("ClickableViewAccessibility")
    private void initLyricsTapToSeek() {
        GestureDetector gestureDetector = new GestureDetector(requireContext(), new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(@NonNull MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(@NonNull MotionEvent e) {
                return handleLyricsTap(e);
            }
        });

        bind.nowPlayingSongLyricsSrollView.setOnTouchListener((v, event) -> {
            updateUserTouchState(event);
            return false;
        });

        bind.nowPlayingSongLyricsTextView.setOnTouchListener((v, event) -> {
            updateUserTouchState(event);
            return gestureDetector.onTouchEvent(event);
        });
    }

    private void updateUserTouchState(@NonNull MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            isUserTouchingLyrics = true;
            if (scrollAnimator != null) {
                scrollAnimator.cancel();
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            isUserTouchingLyrics = false;
            resumeAutoScrollAtMs = System.currentTimeMillis() + 1800L;
        }
    }

    private boolean handleLyricsTap(@NonNull MotionEvent e) {
        if (bind == null || mediaBrowser == null || lineStartOffsets == null || lineEndOffsets == null) {
            return false;
        }

        LyricsList lyricsList = playerBottomSheetViewModel.getLiveLyricsList().getValue();
        if (lyricsList == null || lyricsList.getStructuredLyrics() == null || lyricsList.getStructuredLyrics().isEmpty()) {
            return false;
        }

        StructuredLyrics structuredLyrics = lyricsList.getStructuredLyrics().get(0);
        if (structuredLyrics == null || !structuredLyrics.getSynced() || structuredLyrics.getLine() == null || structuredLyrics.getLine().isEmpty()) {
            return false;
        }

        List<Line> lines = structuredLyrics.getLine();
        if (lineStartOffsets.length != lines.size() || lineEndOffsets.length != lines.size()) {
            return false;
        }

        TextView tv = bind.nowPlayingSongLyricsTextView;
        Layout layout = tv.getLayout();
        if (layout == null) {
            return false;
        }

        int x = (int) e.getX() - tv.getTotalPaddingLeft() + tv.getScrollX();
        int y = (int) e.getY() - tv.getTotalPaddingTop() + tv.getScrollY();
        if (y < 0 || y > layout.getHeight()) {
            return false;
        }

        int visualLine = layout.getLineForVertical(y);
        int charOffset = layout.getOffsetForHorizontal(visualLine, x);

        int tappedLineIndex = -1;
        int totalLength = layout.getText() != null ? layout.getText().length() : 0;
        if (charOffset >= totalLength) {
            tappedLineIndex = lines.size() - 1;
        } else {
            for (int i = 0; i < lines.size(); i++) {
                if (charOffset >= lineStartOffsets[i] && charOffset <= lineEndOffsets[i]) {
                    tappedLineIndex = i;
                    break;
                }
            }
        }

        if (tappedLineIndex < 0) {
            return false;
        }

        Line tappedLine = lines.get(tappedLineIndex);
        if (tappedLine == null || tappedLine.getStart() == null) {
            return false;
        }

        tv.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        mediaBrowser.seekTo(Math.max(0, tappedLine.getStart()));
        isUserTouchingLyrics = false;
        resumeAutoScrollAtMs = 0L;
        lastHighlightedIndex = -1;
        highlightSyncedLine(lines, tappedLineIndex);
        return true;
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
        if (mediaBrowserListenableFuture != null) {
            MediaBrowser.releaseFuture(mediaBrowserListenableFuture);
        }
        mediaBrowser = null;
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
        lineStartOffsets = null;
        lineEndOffsets = null;
        if (scrollAnimator != null) {
            scrollAnimator.cancel();
        }
        bind.nowPlayingSongLyricsSrollView.scrollTo(0, 0);

        if (lyricsList != null && lyricsList.getStructuredLyrics() != null && !lyricsList.getStructuredLyrics().isEmpty()) {
            setSyncLirics(lyricsList);
            bind.nowPlayingSongLyricsTextView.setVisibility(View.VISIBLE);
            bind.emptyDescriptionImageView.setVisibility(View.GONE);
            bind.titleEmptyDescriptionLabel.setVisibility(View.GONE);
            bind.syncLyricsTapButton.setVisibility(View.GONE);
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
        if (lyricsList.getStructuredLyrics() != null && !lyricsList.getStructuredLyrics().isEmpty()) {
            StructuredLyrics structuredLyrics = lyricsList.getStructuredLyrics().get(0);
            if (structuredLyrics != null && structuredLyrics.getLine() != null) {
                List<Line> lines = structuredLyrics.getLine();
                String lyricsText = buildLyricsText(lines, structuredLyrics.getSynced());
                bind.nowPlayingSongLyricsTextView.setText(lyricsText);
            }
        }
    }

    private String buildLyricsText(@NonNull List<Line> lines, boolean recordOffsets) {
        StringBuilder lyricsBuilder = new StringBuilder();
        int[] starts = recordOffsets ? new int[lines.size()] : null;
        int[] ends = recordOffsets ? new int[lines.size()] : null;

        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            String text = (line != null && line.getValue() != null) ? line.getValue().trim() : "";
            int start = lyricsBuilder.length();
            lyricsBuilder.append(text).append("\n");
            if (recordOffsets) {
                starts[i] = start;
                ends[i] = lyricsBuilder.length() - 1;
            }
        }

        if (recordOffsets) {
            lineStartOffsets = starts;
            lineEndOffsets = ends;
        } else {
            lineStartOffsets = null;
            lineEndOffsets = null;
        }

        return lyricsBuilder.toString();
    }

    private void defineProgressHandler() {
        playerBottomSheetViewModel.getLiveLyricsList().removeObservers(getViewLifecycleOwner());
        playerBottomSheetViewModel.getLiveLyricsList().observe(getViewLifecycleOwner(), lyricsList -> {
            releaseHandler();
            if (lyricsList != null) {
                if (lyricsList.getStructuredLyrics() == null
                        || lyricsList.getStructuredLyrics().isEmpty()
                        || lyricsList.getStructuredLyrics().get(0) == null
                        || !lyricsList.getStructuredLyrics().get(0).getSynced()) {
                    return;
                }

                syncLyricsHandler = new Handler(android.os.Looper.getMainLooper());
                syncLyricsRunnable = () -> {
                    if (syncLyricsHandler != null) {
                        if (bind != null) {
                            displaySyncedLyrics();
                        }

                        syncLyricsHandler.postDelayed(syncLyricsRunnable, 250);
                    }
                };

                syncLyricsHandler.postDelayed(syncLyricsRunnable, 250);
            }
        });
    }

    private void displaySyncedLyrics() {
        if (mediaBrowser == null || bind == null) return;
        LyricsList lyricsList = playerBottomSheetViewModel.getLiveLyricsList().getValue();
        int timestamp = (int) (mediaBrowser.getCurrentPosition());

        if (lyricsList != null && lyricsList.getStructuredLyrics() != null && !lyricsList.getStructuredLyrics().isEmpty()) {
            StructuredLyrics structuredLyrics = lyricsList.getStructuredLyrics().get(0);
            if (structuredLyrics == null || !structuredLyrics.getSynced() || structuredLyrics.getLine() == null) {
                return;
            }
            List<Line> lines = structuredLyrics.getLine();
            if (lines.isEmpty()) return;

            int activeIndex = -1;
            for (int i = 0; i < lines.size(); i++) {
                Line line = lines.get(i);
                if (line != null && line.getStart() != null && line.getStart() <= timestamp) {
                    activeIndex = i;
                } else {
                    break;
                }
            }

            highlightSyncedLine(lines, activeIndex);
        }
    }

    private void highlightSyncedLine(@NonNull List<Line> lines, int activeIndex) {
        if (bind == null || !isAdded()) return;
        // Only update text & animate scroll when the active line actually changes!
        if (activeIndex < 0 || activeIndex >= lines.size() || activeIndex == lastHighlightedIndex) return;
        lastHighlightedIndex = activeIndex;

        String lyrics = buildLyricsText(lines, true);
        int startingPosition = lineStartOffsets[activeIndex];
        int endingPosition = lineEndOffsets[activeIndex];

        Spannable spannableString = new SpannableString(lyrics);

        int activeColor = MaterialColors.getColor(bind.nowPlayingSongLyricsTextView, com.google.android.material.R.attr.colorOnSurface);
        int dimColor = requireContext().getResources().getColor(R.color.shadowsLyricsTextColor, null);

        spannableString.setSpan(new ForegroundColorSpan(dimColor), 0, lyrics.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (startingPosition >= 0 && startingPosition < endingPosition && endingPosition <= lyrics.length()) {
            spannableString.setSpan(new ForegroundColorSpan(activeColor), startingPosition, endingPosition, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }

        bind.nowPlayingSongLyricsTextView.setText(spannableString);

        if (!isUserTouchingLyrics && System.currentTimeMillis() >= resumeAutoScrollAtMs) {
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