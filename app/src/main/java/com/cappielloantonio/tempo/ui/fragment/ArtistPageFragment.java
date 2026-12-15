package com.cappielloantonio.tempo.ui.fragment;

import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Rect;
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
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.cappielloantonio.tempo.R;
import com.cappielloantonio.tempo.databinding.FragmentArtistPageBinding;
import com.cappielloantonio.tempo.databinding.ItemArtistPageFooterBinding;
import com.cappielloantonio.tempo.databinding.ItemArtistPageHeaderBinding;
import com.cappielloantonio.tempo.glide.ArtistCoverArtHelper;
import com.cappielloantonio.tempo.helper.recyclerview.GridItemDecoration;
import com.cappielloantonio.tempo.interfaces.ClickCallback;
import com.cappielloantonio.tempo.service.MediaManager;
import com.cappielloantonio.tempo.service.MediaService;
import com.cappielloantonio.tempo.subsonic.models.AlbumID3;
import com.cappielloantonio.tempo.subsonic.models.ArtistID3;
import com.cappielloantonio.tempo.ui.activity.MainActivity;
import com.cappielloantonio.tempo.ui.adapter.AlbumCatalogueAdapter;
import com.cappielloantonio.tempo.ui.adapter.ArtistCatalogueAdapter;
import com.cappielloantonio.tempo.ui.adapter.SongHorizontalAdapter;
import com.cappielloantonio.tempo.util.Constants;
import com.cappielloantonio.tempo.util.MusicUtil;
import com.cappielloantonio.tempo.viewmodel.ArtistPageViewModel;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@UnstableApi
public class ArtistPageFragment extends Fragment implements ClickCallback {
    private FragmentArtistPageBinding bind;
    private ItemArtistPageHeaderBinding headerBind;
    private ItemArtistPageFooterBinding footerBind;
    private MainActivity activity;
    private ArtistPageViewModel artistPageViewModel;

    private SongHorizontalAdapter songHorizontalAdapter;
    private AlbumCatalogueAdapter albumCatalogueAdapter;
    private ArtistCatalogueAdapter artistCatalogueAdapter;

    private ListenableFuture<MediaBrowser> mediaBrowserListenableFuture;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        activity = (MainActivity) getActivity();

        bind = FragmentArtistPageBinding.inflate(inflater, container, false);
        View view = bind.getRoot();
        artistPageViewModel = new ViewModelProvider(requireActivity()).get(ArtistPageViewModel.class);

        initMainRecyclerView(inflater);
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
        headerBind = null;
        footerBind = null;
        bind = null;
    }

    private void init() {
        artistPageViewModel.setArtist(requireArguments().getParcelable(Constants.ARTIST_OBJECT));

        headerBind.mostStreamedSongTextViewClickable.setOnClickListener(v -> {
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
        headerBind.artistNameLabel.setText(artistName);
        bind.animToolbar.setNavigationOnClickListener(v -> activity.navController.navigateUp());

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(bind.appBarLayout, (v, windowInsets) -> {
            androidx.core.graphics.Insets bars = windowInsets.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars());
            v.setPadding(v.getPaddingLeft(), bars.top, v.getPaddingRight(), v.getPaddingBottom());
            return windowInsets;
        });
        androidx.core.view.ViewCompat.requestApplyInsets(bind.appBarLayout);
    }

    private void initMainRecyclerView(@NonNull LayoutInflater inflater) {
        albumCatalogueAdapter = new AlbumCatalogueAdapter(this, false);

        GridLayoutManager gridLayoutManager = new GridLayoutManager(requireContext(), 2);
        gridLayoutManager.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                int albumCount = albumCatalogueAdapter.getItemCount();
                if (position == 0 || position > albumCount) {
                    return 2;
                }
                return 1;
            }
        });

        final int edgePaddingPx = (int) (16 * getResources().getDisplayMetrics().density);
        final int columnSpacingPx = (int) (10 * getResources().getDisplayMetrics().density);

        bind.artistPageRecyclerView.setLayoutManager(gridLayoutManager);
        bind.artistPageRecyclerView.setItemAnimator(null);
        bind.artistPageRecyclerView.setItemViewCacheSize(8);

        headerBind = ItemArtistPageHeaderBinding.inflate(inflater, bind.artistPageRecyclerView, false);
        footerBind = ItemArtistPageFooterBinding.inflate(inflater, bind.artistPageRecyclerView, false);

        SingleViewAdapter headerAdapter = new SingleViewAdapter(headerBind.getRoot());
        SingleViewAdapter footerAdapter = new SingleViewAdapter(footerBind.getRoot());
        ConcatAdapter concatAdapter = new ConcatAdapter(headerAdapter, albumCatalogueAdapter, footerAdapter);

        bind.artistPageRecyclerView.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override
            public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                int position = parent.getChildAdapterPosition(view);
                int albumCount = albumCatalogueAdapter.getItemCount();
                if (position >= 1 && position <= albumCount) {
                    int albumPos = position - 1;
                    int column = albumPos % 2;
                    if (column == 0) {
                        outRect.left = edgePaddingPx;
                        outRect.right = columnSpacingPx / 2;
                    } else {
                        outRect.left = columnSpacingPx / 2;
                        outRect.right = edgePaddingPx;
                    }
                    if (albumPos >= 2) {
                        outRect.top = columnSpacingPx;
                    }
                }
            }
        });
        bind.artistPageRecyclerView.setAdapter(concatAdapter);
    }

    private void initArtistInfo() {
        ArtistID3 currentArtist = artistPageViewModel.getArtist();
        if (getContext() != null && headerBind != null && currentArtist != null) {
            ArtistCoverArtHelper.loadArtistCover(
                    requireContext(),
                    currentArtist.getId(),
                    currentArtist.getCoverArtId(),
                    headerBind.artistBackdropImageView
            );
        }

        artistPageViewModel.getArtistInfo(artistPageViewModel.getArtist().getId()).observe(getViewLifecycleOwner(), artistInfo -> {
            if (artistInfo == null) {
                if (headerBind != null) headerBind.artistPageBioSector.setVisibility(View.GONE);
            } else {
                String normalizedBio = MusicUtil.forceReadableString(artistInfo.getBiography());

                if (headerBind != null)
                    headerBind.artistPageBioSector.setVisibility(!normalizedBio.trim().isEmpty() ? View.VISIBLE : View.GONE);
                if (headerBind != null)
                    headerBind.bioMoreTextViewClickable.setVisibility(artistInfo.getLastFmUrl() != null ? View.VISIBLE : View.GONE);

                if (getContext() != null && headerBind != null) {
                    String preferredCover = artistPageViewModel.getArtist().getCoverArtId();
                    if ((preferredCover == null || preferredCover.trim().isEmpty()) && artistInfo.getLargeImageUrl() != null) {
                        preferredCover = artistInfo.getLargeImageUrl();
                    }
                    ArtistCoverArtHelper.loadArtistCover(
                            requireContext(),
                            artistPageViewModel.getArtist().getId(),
                            preferredCover,
                            headerBind.artistBackdropImageView
                    );
                }

                if (headerBind != null) {
                    headerBind.bioTextView.setText(normalizedBio);
                    headerBind.bioTextView.setVisibility(View.GONE);
                    headerBind.bioHeaderRow.setOnClickListener(v -> {
                        if (headerBind == null) return;
                        boolean expanded = headerBind.bioTextView.getVisibility() == View.VISIBLE;
                        headerBind.bioTextView.setVisibility(expanded ? View.GONE : View.VISIBLE);
                    });
                }

                if (headerBind != null) headerBind.bioMoreTextViewClickable.setOnClickListener(v -> {
                    if (headerBind == null) return;
                    if (headerBind.bioTextView.getVisibility() == View.GONE) {
                        headerBind.bioTextView.setVisibility(View.VISIBLE);
                    } else if (artistInfo.getLastFmUrl() != null) {
                        Intent intent = new Intent(Intent.ACTION_VIEW);
                        intent.setData(Uri.parse(artistInfo.getLastFmUrl()));
                        startActivity(intent);
                    } else {
                        headerBind.bioTextView.setVisibility(View.GONE);
                    }
                });
            }
        });
    }

    private void initPlayButtons() {
        headerBind.artistPageShuffleButton.setOnClickListener(v -> {
            artistPageViewModel.getArtistShuffleList().observe(getViewLifecycleOwner(), songs -> {
                if (!songs.isEmpty()) {
                    MediaManager.startQueue(mediaBrowserListenableFuture, songs, 0);
                    activity.setBottomSheetInPeek(true);
                } else {
                    Toast.makeText(requireContext(), getString(R.string.artist_error_retrieving_tracks), Toast.LENGTH_SHORT).show();
                }
            });
        });

        headerBind.artistPageRadioButton.setOnClickListener(v -> {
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
        headerBind.mostStreamedSongRecyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));

        songHorizontalAdapter = new SongHorizontalAdapter(this, true, true, null);
        headerBind.mostStreamedSongRecyclerView.setAdapter(songHorizontalAdapter);
        artistPageViewModel.getArtistTopSongList().observe(getViewLifecycleOwner(), songs -> {
            if (songs == null) {
                if (headerBind != null) headerBind.artistPageTopSongsSector.setVisibility(View.GONE);
            } else {
                if (headerBind != null)
                    headerBind.artistPageTopSongsSector.setVisibility(!songs.isEmpty() ? View.VISIBLE : View.GONE);
                if (headerBind != null)
                    headerBind.artistPageShuffleButton.setEnabled(!songs.isEmpty());
                List<com.cappielloantonio.tempo.subsonic.models.Child> sortedSongs = new ArrayList<>(songs);
                boolean hasPlayCounts = false;
                for (com.cappielloantonio.tempo.subsonic.models.Child s : sortedSongs) {
                    if (s != null && s.getPlayCount() != null && s.getPlayCount() > 0) {
                        hasPlayCounts = true;
                        break;
                    }
                }
                if (hasPlayCounts) {
                    sortedSongs.sort(java.util.Comparator.comparing(
                            com.cappielloantonio.tempo.subsonic.models.Child::getPlayCount,
                            java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())
                    ));
                }
                songHorizontalAdapter.setItems(sortedSongs.size() > 5 ? new ArrayList<>(sortedSongs.subList(0, 5)) : sortedSongs);
            }
        });
    }

    private void initAlbumsView() {
        artistPageViewModel.getAlbumList().observe(getViewLifecycleOwner(), albums -> {
            if (albums == null || albums.isEmpty()) {
                if (headerBind != null) headerBind.artistPageAlbumsHeader.setVisibility(View.GONE);
                albumCatalogueAdapter.setItems(Collections.emptyList());
            } else {
                if (headerBind != null) headerBind.artistPageAlbumsHeader.setVisibility(View.VISIBLE);
                albumCatalogueAdapter.setItems(albums);

                ArtistID3 currentArtist = artistPageViewModel.getArtist();
                if (currentArtist != null) {
                    for (AlbumID3 album : albums) {
                        if (album != null && album.getCoverArtId() != null && !album.getCoverArtId().trim().isEmpty()) {
                            ArtistCoverArtHelper.putCachedFallback(currentArtist.getId(), album.getCoverArtId());
                            if ((currentArtist.getCoverArtId() == null || currentArtist.getCoverArtId().trim().isEmpty())
                                    && getContext() != null && headerBind != null) {
                                ArtistCoverArtHelper.loadArtistCover(
                                        requireContext(),
                                        currentArtist.getId(),
                                        album.getCoverArtId(),
                                        headerBind.artistBackdropImageView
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
        footerBind.similarArtistsRecyclerView.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        footerBind.similarArtistsRecyclerView.addItemDecoration(new GridItemDecoration(2, 20, false));
        footerBind.similarArtistsRecyclerView.setHasFixedSize(false);
        footerBind.similarArtistsRecyclerView.setNestedScrollingEnabled(false);
        footerBind.similarArtistsRecyclerView.setItemAnimator(null);

        artistCatalogueAdapter = new ArtistCatalogueAdapter(this);
        footerBind.similarArtistsRecyclerView.setAdapter(artistCatalogueAdapter);

        artistPageViewModel.getArtistInfo(artistPageViewModel.getArtist().getId()).observe(getViewLifecycleOwner(), artist -> {
            if (artist == null) {
                if (footerBind != null) footerBind.similarArtistSector.setVisibility(View.GONE);
            } else {
                if (footerBind != null && artist.getSimilarArtists() != null)
                    footerBind.similarArtistSector.setVisibility(!artist.getSimilarArtists().isEmpty() ? View.VISIBLE : View.GONE);

                List<ArtistID3> artists = new ArrayList<>();

                if (artist.getSimilarArtists() != null) {
                    artists.addAll(artist.getSimilarArtists());
                }

                artistCatalogueAdapter.setItems(artists);
            }
        });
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

    private static class SingleViewAdapter extends RecyclerView.Adapter<SingleViewAdapter.Holder> {
        private final View view;

        SingleViewAdapter(@NonNull View view) {
            this.view = view;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (view.getParent() instanceof ViewGroup) {
                ((ViewGroup) view.getParent()).removeView(view);
            }
            Holder holder = new Holder(view);
            holder.setIsRecyclable(false);
            return holder;
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
        }

        @Override
        public int getItemCount() {
            return 1;
        }

        static class Holder extends RecyclerView.ViewHolder {
            Holder(@NonNull View itemView) {
                super(itemView);
            }
        }
    }
}
