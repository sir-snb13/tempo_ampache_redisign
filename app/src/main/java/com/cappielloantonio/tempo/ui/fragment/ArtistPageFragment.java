package com.cappielloantonio.tempo.ui.fragment;

import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaBrowser;
import androidx.media3.session.SessionToken;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.cappielloantonio.tempo.R;
import com.cappielloantonio.tempo.databinding.FragmentArtistPageBinding;
import com.cappielloantonio.tempo.glide.ArtistCoverArtHelper;
import com.cappielloantonio.tempo.glide.CustomGlideRequest;
import com.cappielloantonio.tempo.helper.recyclerview.CustomLinearSnapHelper;
import com.cappielloantonio.tempo.helper.recyclerview.GridItemDecoration;
import com.cappielloantonio.tempo.interfaces.ClickCallback;
import com.cappielloantonio.tempo.service.MediaManager;
import com.cappielloantonio.tempo.service.MediaService;
import com.cappielloantonio.tempo.subsonic.models.AlbumID3;
import com.cappielloantonio.tempo.subsonic.models.ArtistID3;
import com.cappielloantonio.tempo.ui.activity.MainActivity;
import com.cappielloantonio.tempo.ui.adapter.AlbumArtistPageOrSimilarAdapter;
import com.cappielloantonio.tempo.ui.adapter.AlbumCatalogueAdapter;
import com.cappielloantonio.tempo.ui.adapter.ArtistCatalogueAdapter;
import com.cappielloantonio.tempo.ui.adapter.ArtistSimilarAdapter;
import com.cappielloantonio.tempo.ui.adapter.SongHorizontalAdapter;
import com.cappielloantonio.tempo.util.Constants;
import com.cappielloantonio.tempo.util.MusicUtil;
import com.cappielloantonio.tempo.util.Preferences;
import com.cappielloantonio.tempo.viewmodel.ArtistPageViewModel;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@UnstableApi
public class ArtistPageFragment extends Fragment implements ClickCallback {
    private FragmentArtistPageBinding bind;
    private MainActivity activity;
    private ArtistPageViewModel artistPageViewModel;

    private SongHorizontalAdapter songHorizontalAdapter;
    private AlbumCatalogueAdapter albumCatalogueAdapter;
    private ArtistCatalogueAdapter artistCatalogueAdapter;

    private List<AlbumID3> allArtistAlbums = Collections.emptyList();
    private int displayedAlbumCount = 0;
    private boolean isAppendingAlbums = false;
    private static final int ALBUM_PAGE_SIZE = 12;

    private ListenableFuture<MediaBrowser> mediaBrowserListenableFuture;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        activity = (MainActivity) getActivity();

        bind = FragmentArtistPageBinding.inflate(inflater, container, false);
        View view = bind.getRoot();
        artistPageViewModel = new ViewModelProvider(requireActivity()).get(ArtistPageViewModel.class);

        init();
        initAppBar();
        initArtistInfo();
        initPlayButtons();
        initTopSongsView();
        initAlbumsView();
        initSimilarArtistsView();

        return view;
    }

    @Override
    public void onStart() {
        super.onStart();

        initializeMediaBrowser();
    }

    @Override
    public void onStop() {
        releaseMediaBrowser();
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        bind = null;
    }

    private void init() {
        artistPageViewModel.setArtist(requireArguments().getParcelable(Constants.ARTIST_OBJECT));

        bind.mostStreamedSongTextViewClickable.setOnClickListener(v -> {
            Bundle bundle = new Bundle();
            bundle.putString(Constants.MEDIA_BY_ARTIST, Constants.MEDIA_BY_ARTIST);
            bundle.putParcelable(Constants.ARTIST_OBJECT, artistPageViewModel.getArtist());
            activity.navController.navigate(R.id.action_artistPageFragment_to_songListPageFragment, bundle);
        });
    }

    private void initAppBar() {
        activity.setSupportActionBar(bind.animToolbar);
        if (activity.getSupportActionBar() != null)
            activity.getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        String artistName = artistPageViewModel.getArtist() != null ? artistPageViewModel.getArtist().getName() : "";
        bind.animToolbar.setTitle(artistName);
        bind.artistNameLabel.setText(artistName);
        bind.animToolbar.setNavigationOnClickListener(v -> activity.navController.navigateUp());

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(bind.appBarLayout, (v, windowInsets) -> {
            androidx.core.graphics.Insets bars = windowInsets.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars());
            v.setPadding(v.getPaddingLeft(), bars.top, v.getPaddingRight(), v.getPaddingBottom());
            return windowInsets;
        });
        androidx.core.view.ViewCompat.requestApplyInsets(bind.appBarLayout);
    }

    private void initArtistInfo() {
        ArtistID3 currentArtist = artistPageViewModel.getArtist();
        if (getContext() != null && bind != null && currentArtist != null) {
            ArtistCoverArtHelper.loadArtistCover(
                    requireContext(),
                    currentArtist.getId(),
                    currentArtist.getCoverArtId(),
                    bind.artistBackdropImageView
            );
        }

        artistPageViewModel.getArtistInfo(artistPageViewModel.getArtist().getId()).observe(getViewLifecycleOwner(), artistInfo -> {
            if (artistInfo == null) {
                if (bind != null) bind.artistPageBioSector.setVisibility(View.GONE);
            } else {
                String normalizedBio = MusicUtil.forceReadableString(artistInfo.getBiography());

                if (bind != null)
                    bind.artistPageBioSector.setVisibility(!normalizedBio.trim().isEmpty() ? View.VISIBLE : View.GONE);
                if (bind != null)
                    bind.bioMoreTextViewClickable.setVisibility(artistInfo.getLastFmUrl() != null ? View.VISIBLE : View.GONE);

                if (getContext() != null && bind != null) {
                    String preferredCover = artistPageViewModel.getArtist().getCoverArtId();
                    if ((preferredCover == null || preferredCover.trim().isEmpty()) && artistInfo.getLargeImageUrl() != null) {
                        preferredCover = artistInfo.getLargeImageUrl();
                    }
                    ArtistCoverArtHelper.loadArtistCover(
                            requireContext(),
                            artistPageViewModel.getArtist().getId(),
                            preferredCover,
                            bind.artistBackdropImageView
                    );
                }

                if (bind != null) {
                    bind.bioTextView.setText(normalizedBio);
                    bind.bioTextView.setVisibility(View.GONE);
                    bind.bioHeaderRow.setOnClickListener(v -> {
                        if (bind == null) return;
                        boolean expanded = bind.bioTextView.getVisibility() == View.VISIBLE;
                        bind.bioTextView.setVisibility(expanded ? View.GONE : View.VISIBLE);
                    });
                }

                if (bind != null) bind.bioMoreTextViewClickable.setOnClickListener(v -> {
                    if (bind == null) return;
                    if (bind.bioTextView.getVisibility() == View.GONE) {
                        bind.bioTextView.setVisibility(View.VISIBLE);
                    } else if (artistInfo.getLastFmUrl() != null) {
                        Intent intent = new Intent(Intent.ACTION_VIEW);
                        intent.setData(Uri.parse(artistInfo.getLastFmUrl()));
                        startActivity(intent);
                    } else {
                        bind.bioTextView.setVisibility(View.GONE);
                    }
                });
            }
        });
    }

    private void initPlayButtons() {
        bind.artistPageShuffleButton.setOnClickListener(v -> {
            artistPageViewModel.getArtistShuffleList().observe(getViewLifecycleOwner(), songs -> {
                if (!songs.isEmpty()) {
                    MediaManager.startQueue(mediaBrowserListenableFuture, songs, 0);
                    activity.setBottomSheetInPeek(true);
                } else {
                    Toast.makeText(requireContext(), getString(R.string.artist_error_retrieving_tracks), Toast.LENGTH_SHORT).show();
                }
            });
        });

        bind.artistPageRadioButton.setOnClickListener(v -> {
            artistPageViewModel.getArtistInstantMix().observe(getViewLifecycleOwner(), songs -> {
                if (!songs.isEmpty()) {
                    MediaManager.startQueue(mediaBrowserListenableFuture, songs, 0);
                    activity.setBottomSheetInPeek(true);
                } else {
                    Toast.makeText(requireContext(), getString(R.string.artist_error_retrieving_radio), Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void initTopSongsView() {
        bind.mostStreamedSongRecyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));

        songHorizontalAdapter = new SongHorizontalAdapter(this, true, true, null);
        bind.mostStreamedSongRecyclerView.setAdapter(songHorizontalAdapter);
        artistPageViewModel.getArtistTopSongList().observe(getViewLifecycleOwner(), songs -> {
            if (songs == null) {
                if (bind != null) bind.artistPageTopSongsSector.setVisibility(View.GONE);
            } else {
                if (bind != null)
                    bind.artistPageTopSongsSector.setVisibility(!songs.isEmpty() ? View.VISIBLE : View.GONE);
                if (bind != null)
                    bind.artistPageShuffleButton.setEnabled(!songs.isEmpty());
                songHorizontalAdapter.setItems(songs.size() > 5 ? new ArrayList<>(songs.subList(0, 5)) : songs);
            }
        });
    }

    private void initAlbumsView() {
        bind.albumsRecyclerView.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        bind.albumsRecyclerView.addItemDecoration(new GridItemDecoration(2, 20, false));
        bind.albumsRecyclerView.setHasFixedSize(false);
        bind.albumsRecyclerView.setNestedScrollingEnabled(false);
        bind.albumsRecyclerView.setItemAnimator(null);

        albumCatalogueAdapter = new AlbumCatalogueAdapter(this, false);
        bind.albumsRecyclerView.setAdapter(albumCatalogueAdapter);

        bind.fragmentArtistPageNestedScrollView.setOnScrollChangeListener(
                (androidx.core.widget.NestedScrollView.OnScrollChangeListener) (v, scrollX, scrollY, oldScrollX, oldScrollY) -> {
                    if (isAppendingAlbums || displayedAlbumCount >= allArtistAlbums.size() || v.getChildCount() == 0) {
                        return;
                    }
                    int contentHeight = v.getChildAt(0).getMeasuredHeight();
                    int remaining = contentHeight - v.getMeasuredHeight() - scrollY;
                    if (remaining <= 900) {
                        isAppendingAlbums = true;
                        int nextCount = Math.min(displayedAlbumCount + ALBUM_PAGE_SIZE, allArtistAlbums.size());
                        displayedAlbumCount = nextCount;
                        final List<AlbumID3> nextSlice = new ArrayList<>(allArtistAlbums.subList(0, displayedAlbumCount));
                        v.post(() -> {
                            if (bind != null && albumCatalogueAdapter != null) {
                                albumCatalogueAdapter.setItems(nextSlice);
                            }
                            isAppendingAlbums = false;
                        });
                    }
                }
        );

        artistPageViewModel.getAlbumList().observe(getViewLifecycleOwner(), albums -> {
            if (albums == null) {
                allArtistAlbums = Collections.emptyList();
                displayedAlbumCount = 0;
                if (bind != null) bind.artistPageAlbumsSector.setVisibility(View.GONE);
            } else {
                if (bind != null)
                    bind.artistPageAlbumsSector.setVisibility(!albums.isEmpty() ? View.VISIBLE : View.GONE);
                allArtistAlbums = new ArrayList<>(albums);
                displayedAlbumCount = Math.min(ALBUM_PAGE_SIZE, allArtistAlbums.size());
                isAppendingAlbums = false;
                albumCatalogueAdapter.setItems(new ArrayList<>(allArtistAlbums.subList(0, displayedAlbumCount)));

                ArtistID3 currentArtist = artistPageViewModel.getArtist();
                if (currentArtist != null) {
                    for (AlbumID3 album : albums) {
                        if (album != null && album.getCoverArtId() != null && !album.getCoverArtId().trim().isEmpty()) {
                            ArtistCoverArtHelper.putCachedFallback(currentArtist.getId(), album.getCoverArtId());
                            if ((currentArtist.getCoverArtId() == null || currentArtist.getCoverArtId().trim().isEmpty())
                                    && getContext() != null && bind != null) {
                                ArtistCoverArtHelper.loadArtistCover(
                                        requireContext(),
                                        currentArtist.getId(),
                                        album.getCoverArtId(),
                                        bind.artistBackdropImageView
                                );
                            }
                            break;
                        }
                    }
                }
            }
        });
    }

    private void initSimilarArtistsView() {
        bind.similarArtistsRecyclerView.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        bind.similarArtistsRecyclerView.addItemDecoration(new GridItemDecoration(2, 20, false));
        bind.similarArtistsRecyclerView.setHasFixedSize(false);
        bind.similarArtistsRecyclerView.setNestedScrollingEnabled(false);
        bind.similarArtistsRecyclerView.setItemAnimator(null);

        artistCatalogueAdapter = new ArtistCatalogueAdapter(this);
        bind.similarArtistsRecyclerView.setAdapter(artistCatalogueAdapter);

        artistPageViewModel.getArtistInfo(artistPageViewModel.getArtist().getId()).observe(getViewLifecycleOwner(), artist -> {
            if (artist == null) {
                if (bind != null) bind.similarArtistSector.setVisibility(View.GONE);
            } else {
                if (bind != null && artist.getSimilarArtists() != null)
                    bind.similarArtistSector.setVisibility(!artist.getSimilarArtists().isEmpty() ? View.VISIBLE : View.GONE);

                List<ArtistID3> artists = new ArrayList<>();

                if (artist.getSimilarArtists() != null) {
                    artists.addAll(artist.getSimilarArtists());
                }

                artistCatalogueAdapter.setItems(artists);
            }
        });

        CustomLinearSnapHelper similarArtistSnapHelper = new CustomLinearSnapHelper();
        similarArtistSnapHelper.attachToRecyclerView(bind.similarArtistsRecyclerView);
    }

    private void initializeMediaBrowser() {
        mediaBrowserListenableFuture = new MediaBrowser.Builder(requireContext(), new SessionToken(requireContext(), new ComponentName(requireContext(), MediaService.class))).buildAsync();
    }

    private void releaseMediaBrowser() {
        MediaBrowser.releaseFuture(mediaBrowserListenableFuture);
    }

    @Override
    public void onMediaClick(Bundle bundle) {
        MediaManager.startQueue(mediaBrowserListenableFuture, bundle.getParcelableArrayList(Constants.TRACKS_OBJECT), bundle.getInt(Constants.ITEM_POSITION));
        activity.setBottomSheetInPeek(true);
    }

    @Override
    public void onMediaLongClick(Bundle bundle) {
        Navigation.findNavController(requireView()).navigate(R.id.songBottomSheetDialog, bundle);
    }

    @Override
    public void onAlbumClick(Bundle bundle) {
        Navigation.findNavController(requireView()).navigate(R.id.albumPageFragment, bundle);
    }

    @Override
    public void onAlbumLongClick(Bundle bundle) {
        Navigation.findNavController(requireView()).navigate(R.id.albumBottomSheetDialog, bundle);
    }

    @Override
    public void onArtistClick(Bundle bundle) {
        Navigation.findNavController(requireView()).navigate(R.id.artistPageFragment, bundle);
    }

    @Override
    public void onArtistLongClick(Bundle bundle) {
        Navigation.findNavController(requireView()).navigate(R.id.artistBottomSheetDialog, bundle);
    }
}