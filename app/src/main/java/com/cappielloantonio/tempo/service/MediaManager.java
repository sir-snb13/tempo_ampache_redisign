package com.cappielloantonio.tempo.service;

import android.content.ComponentName;

import androidx.annotation.OptIn;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaBrowser;
import androidx.media3.session.SessionToken;

import com.cappielloantonio.tempo.App;
import com.cappielloantonio.tempo.interfaces.MediaIndexCallback;
import com.cappielloantonio.tempo.model.Chronology;
import com.cappielloantonio.tempo.repository.ChronologyRepository;
import com.cappielloantonio.tempo.repository.QueueRepository;
import com.cappielloantonio.tempo.repository.SongRepository;
import com.cappielloantonio.tempo.subsonic.models.Child;
import com.cappielloantonio.tempo.subsonic.models.InternetRadioStation;
import com.cappielloantonio.tempo.subsonic.models.PodcastEpisode;
import com.cappielloantonio.tempo.util.MappingUtil;
import com.cappielloantonio.tempo.util.Preferences;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

public class MediaManager {
    private static final String TAG = "MediaManager";

    private static void withBrowser(ListenableFuture<MediaBrowser> future, Consumer<MediaBrowser> action) {
        if (future == null) return;
        future.addListener(() -> {
            try {
                if (future.isDone() && !future.isCancelled()) {
                    MediaBrowser browser = future.get();
                    if (browser != null) {
                        action.accept(browser);
                    }
                }
            } catch (ExecutionException | InterruptedException | CancellationException e) {
                e.printStackTrace();
            }
        }, ContextCompat.getMainExecutor(App.getContext()));
    }

    public static void reset(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture) {
        withBrowser(mediaBrowserListenableFuture, browser -> {
            if (browser.isPlaying()) {
                browser.pause();
            }
            browser.stop();
            browser.clearMediaItems();
            clearDatabase();
        });
    }

    public static void hide(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture) {
        withBrowser(mediaBrowserListenableFuture, browser -> {
            if (browser.isPlaying()) {
                browser.pause();
            }
        });
    }

    public static void check(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture) {
        withBrowser(mediaBrowserListenableFuture, browser -> {
            if (browser.getMediaItemCount() < 1) {
                List<Child> media = getQueueRepository().getMedia();
                if (media != null && !media.isEmpty()) {
                    init(mediaBrowserListenableFuture, media);
                }
            }
        });
    }

    public static void init(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture, List<Child> media) {
        withBrowser(mediaBrowserListenableFuture, browser -> {
            browser.clearMediaItems();
            browser.setMediaItems(MappingUtil.mapMediaItems(media));
            browser.seekTo(getQueueRepository().getLastPlayedMediaIndex(), getQueueRepository().getLastPlayedMediaTimestamp());
            browser.prepare();
        });
    }

    public static void startQueue(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture, List<Child> media, int startIndex) {
        if (mediaBrowserListenableFuture != null && media != null && !media.isEmpty()) {
            int safeIndex = Math.max(0, Math.min(startIndex, media.size() - 1));
            withBrowser(mediaBrowserListenableFuture, browser -> {
                browser.clearMediaItems();
                browser.setMediaItems(MappingUtil.mapMediaItems(media), safeIndex, 0);
                browser.prepare();
                browser.play();
                enqueueDatabase(media, true, 0);
            });
        }
    }

    public static void startQueue(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture, Child media) {
        if (media == null) return;
        withBrowser(mediaBrowserListenableFuture, browser -> {
            browser.clearMediaItems();
            browser.setMediaItem(MappingUtil.mapMediaItem(media));
            browser.prepare();
            browser.play();
            enqueueDatabase(media, true, 0);
        });
    }

    public static void startRadio(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture, InternetRadioStation internetRadioStation) {
        if (internetRadioStation == null) return;
        withBrowser(mediaBrowserListenableFuture, browser -> {
            browser.clearMediaItems();
            browser.setMediaItem(MappingUtil.mapInternetRadioStation(internetRadioStation));
            browser.prepare();
            browser.play();
        });
    }

    public static void startPodcast(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture, PodcastEpisode podcastEpisode) {
        if (podcastEpisode == null) return;
        withBrowser(mediaBrowserListenableFuture, browser -> {
            browser.clearMediaItems();
            browser.setMediaItem(MappingUtil.mapMediaItem(podcastEpisode));
            browser.prepare();
            browser.play();
        });
    }

    public static void enqueue(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture, List<Child> media, boolean playImmediatelyAfter) {
        if (media == null || media.isEmpty()) return;
        withBrowser(mediaBrowserListenableFuture, browser -> {
            if (playImmediatelyAfter && browser.getNextMediaItemIndex() != -1) {
                int nextIdx = browser.getNextMediaItemIndex();
                enqueueDatabase(media, false, nextIdx);
                browser.addMediaItems(nextIdx, MappingUtil.mapMediaItems(media));
            } else {
                enqueueDatabase(media, false, browser.getMediaItemCount());
                browser.addMediaItems(MappingUtil.mapMediaItems(media));
            }
        });
    }

    public static void enqueue(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture, Child media, boolean playImmediatelyAfter) {
        if (media == null) return;
        withBrowser(mediaBrowserListenableFuture, browser -> {
            if (playImmediatelyAfter && browser.getNextMediaItemIndex() != -1) {
                int nextIdx = browser.getNextMediaItemIndex();
                enqueueDatabase(media, false, nextIdx);
                browser.addMediaItem(nextIdx, MappingUtil.mapMediaItem(media));
            } else {
                enqueueDatabase(media, false, browser.getMediaItemCount());
                browser.addMediaItem(MappingUtil.mapMediaItem(media));
            }
        });
    }

    public static void shuffle(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture, List<Child> media, int startIndex, int endIndex) {
        if (media == null || startIndex < 0 || endIndex < startIndex || endIndex >= media.size()) return;
        withBrowser(mediaBrowserListenableFuture, browser -> {
            browser.removeMediaItems(startIndex, endIndex + 1);
            browser.addMediaItems(startIndex, MappingUtil.mapMediaItems(media).subList(startIndex, endIndex + 1));
            swapDatabase(media);
        });
    }

    public static void swap(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture, List<Child> media, int from, int to) {
        withBrowser(mediaBrowserListenableFuture, browser -> {
            browser.moveMediaItem(from, to);
            swapDatabase(media);
        });
    }

    public static void remove(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture, List<Child> media, int toRemove) {
        withBrowser(mediaBrowserListenableFuture, browser -> {
            if (browser.getMediaItemCount() > 1 && browser.getCurrentMediaItemIndex() != toRemove) {
                browser.removeMediaItem(toRemove);
                removeDatabase(media, toRemove);
            } else {
                removeDatabase(media, -1);
            }
        });
    }

    public static void removeRange(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture, List<Child> media, int fromItem, int toItem) {
        withBrowser(mediaBrowserListenableFuture, browser -> {
            browser.removeMediaItems(fromItem, toItem);
            removeRangeDatabase(media, fromItem, toItem);
        });
    }

    public static void getCurrentIndex(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture, MediaIndexCallback callback) {
        withBrowser(mediaBrowserListenableFuture, browser -> {
            callback.onRecovery(browser.getCurrentMediaItemIndex());
        });
    }

    public static void setLastPlayedTimestamp(MediaItem mediaItem) {
        if (mediaItem != null) getQueueRepository().setLastPlayedTimestamp(mediaItem.mediaId);
    }

    public static void setPlayingPausedTimestamp(MediaItem mediaItem, long ms) {
        if (mediaItem != null)
            getQueueRepository().setPlayingPausedTimestamp(mediaItem.mediaId, ms);
    }

    public static void scrobble(MediaItem mediaItem, boolean submission) {
        if (mediaItem != null && Preferences.isScrobblingEnabled()) {
            String id = null;
            if (mediaItem.mediaMetadata != null && mediaItem.mediaMetadata.extras != null) {
                id = mediaItem.mediaMetadata.extras.getString("id");
            }
            if (id == null || id.isEmpty()) {
                id = mediaItem.mediaId;
            }
            if (id != null && !id.isEmpty()) {
                getSongRepository().scrobble(id, submission);
            }
        }
    }

    @OptIn(markerClass = UnstableApi.class)
    public static void continuousPlay(MediaItem mediaItem) {
        if (mediaItem != null && Preferences.isContinuousPlayEnabled() && Preferences.isInstantMixUsable()) {
            Preferences.setLastInstantMix();

            LiveData<List<Child>> instantMix = getSongRepository().getInstantMix(mediaItem.mediaId, 10);
            instantMix.observeForever(new Observer<List<Child>>() {
                @Override
                public void onChanged(List<Child> media) {
                    if (media != null && !media.isEmpty()) {
                        ListenableFuture<MediaBrowser> mediaBrowserListenableFuture = new MediaBrowser.Builder(
                                App.getContext(),
                                new SessionToken(App.getContext(), new ComponentName(App.getContext(), MediaService.class))
                        ).buildAsync();

                        withBrowser(mediaBrowserListenableFuture, browser -> {
                            if (browser.getNextMediaItemIndex() != -1) {
                                int nextIdx = browser.getNextMediaItemIndex();
                                enqueueDatabase(media, false, nextIdx);
                                browser.addMediaItems(nextIdx, MappingUtil.mapMediaItems(media));
                            } else {
                                enqueueDatabase(media, false, browser.getMediaItemCount());
                                browser.addMediaItems(MappingUtil.mapMediaItems(media));
                            }
                            MediaBrowser.releaseFuture(mediaBrowserListenableFuture);
                        });
                    }

                    instantMix.removeObserver(this);
                }
            });
        }
    }

    public static void saveChronology(MediaItem mediaItem) {
        if (mediaItem != null) {
            getChronologyRepository().insert(new Chronology(mediaItem));
        }
    }

    private static QueueRepository getQueueRepository() {
        return new QueueRepository();
    }

    private static SongRepository getSongRepository() {
        return new SongRepository();
    }

    private static ChronologyRepository getChronologyRepository() {
        return new ChronologyRepository();
    }

    private static void enqueueDatabase(List<Child> media, boolean reset, int afterIndex) {
        getQueueRepository().insertAll(media, reset, afterIndex);
    }

    private static void enqueueDatabase(Child media, boolean reset, int afterIndex) {
        getQueueRepository().insert(media, reset, afterIndex);
    }

    private static void swapDatabase(List<Child> media) {
        getQueueRepository().insertAll(media, true, 0);
    }

    private static void removeDatabase(List<Child> media, int toRemove) {
        if (toRemove != -1) {
            media.remove(toRemove);
            getQueueRepository().insertAll(media, true, 0);
        }
    }

    private static void removeRangeDatabase(List<Child> media, int fromItem, int toItem) {
        if (media != null && fromItem >= 0 && toItem <= media.size() && fromItem < toItem) {
            media.subList(fromItem, toItem).clear();
            getQueueRepository().insertAll(media, true, 0);
        }
    }

    public static void clearDatabase() {
        getQueueRepository().deleteAll();
    }
}
