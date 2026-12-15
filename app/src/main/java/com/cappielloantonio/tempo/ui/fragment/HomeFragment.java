package com.cappielloantonio.tempo.ui.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.media3.common.util.UnstableApi;

import com.cappielloantonio.tempo.R;
import com.cappielloantonio.tempo.databinding.FragmentHomeBinding;
import com.cappielloantonio.tempo.ui.activity.MainActivity;
import com.cappielloantonio.tempo.ui.fragment.pager.HomePager;
import com.cappielloantonio.tempo.util.Preferences;
import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;

import java.util.Objects;

@UnstableApi
public class HomeFragment extends Fragment {
    private static final String TAG = "HomeFragment";

    private FragmentHomeBinding bind;
    private MainActivity activity;

    private MaterialToolbar materialToolbar;
    private AppBarLayout appBarLayout;
    private TabLayout tabLayout;
    private boolean isTabLayoutEnabled = false;
    private AppBarLayout.OnOffsetChangedListener appBarOnOffsetChangedListener;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        activity = (MainActivity) getActivity();
        bind = FragmentHomeBinding.inflate(inflater, container, false);
        return bind.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        initAppBar();
        initHomePager();
    }

    @Override
    public void onStart() {
        super.onStart();

        activity.setBottomNavigationBarVisibility(true);
        activity.setBottomSheetVisibility(true);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        bind = null;

        if (appBarLayout != null && appBarOnOffsetChangedListener != null) {
            appBarLayout.removeOnOffsetChangedListener(appBarOnOffsetChangedListener);
        }
        appBarOnOffsetChangedListener = null;
    }

    private void initAppBar() {
        appBarLayout = bind.getRoot().findViewById(R.id.toolbar_fragment);
        materialToolbar = bind.getRoot().findViewById(R.id.toolbar);

        activity.setSupportActionBar(materialToolbar);
        Objects.requireNonNull(materialToolbar.getOverflowIcon()).setTint(requireContext().getResources().getColor(R.color.titleTextColor, null));

        tabLayout = new TabLayout(requireContext());
        tabLayout.setTabGravity(TabLayout.GRAVITY_FILL);
        tabLayout.setTabMode(TabLayout.MODE_FIXED);

        float density = getResources().getDisplayMetrics().density;
        AppBarLayout.LayoutParams tabParams = new AppBarLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (42 * density)
        );
        tabParams.setMargins((int) (16 * density), (int) (4 * density), (int) (16 * density), (int) (6 * density));
        tabParams.setScrollFlags(AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL | AppBarLayout.LayoutParams.SCROLL_FLAG_ENTER_ALWAYS);
        tabLayout.setLayoutParams(tabParams);
        tabLayout.setBackgroundResource(R.drawable.bg_m3_top_bar);
        tabLayout.setClipToPadding(false);
        tabLayout.setClipToOutline(true);
        tabLayout.setPadding((int) (4 * density), (int) (4 * density), (int) (4 * density), (int) (4 * density));
        tabLayout.setSelectedTabIndicator(R.drawable.bg_m3_tab_pill);
        tabLayout.setSelectedTabIndicatorGravity(TabLayout.INDICATOR_GRAVITY_STRETCH);
        tabLayout.setTabIndicatorFullWidth(true);
        tabLayout.setSelectedTabIndicatorColor(MaterialColors.getColor(tabLayout, com.google.android.material.R.attr.colorSecondaryContainer));
        tabLayout.setTabTextColors(
                MaterialColors.getColor(tabLayout, com.google.android.material.R.attr.colorOnSurfaceVariant),
                MaterialColors.getColor(tabLayout, com.google.android.material.R.attr.colorOnSecondaryContainer)
        );
        tabLayout.setTabRippleColor(null);

        appBarLayout.addView(tabLayout);

        appBarOnOffsetChangedListener = new AppBarLayout.OnOffsetChangedListener() {
            @Override
            public void onOffsetChanged(AppBarLayout appBar, int verticalOffset) {
                if (bind == null || tabLayout == null) {
                    return;
                }

                int totalRange = appBar.getTotalScrollRange();
                if (totalRange <= 0) {
                    return;
                }

                float fraction = Math.min(1f, Math.abs(verticalOffset) / (float) totalRange);
                tabLayout.setAlpha(1f - fraction);
                tabLayout.setTranslationY(-tabLayout.getHeight() * fraction);

                if (isTabLayoutEnabled && fraction >= 0.95f) {
                    tabLayout.setEnabled(false);
                    tabLayout.setVisibility(View.INVISIBLE);
                } else if (isTabLayoutEnabled) {
                    tabLayout.setEnabled(true);
                    tabLayout.setVisibility(View.VISIBLE);
                }
            }
        };

        appBarLayout.addOnOffsetChangedListener(appBarOnOffsetChangedListener);
    }

    private void initHomePager() {
        HomePager pager = new HomePager(this);

        pager.addFragment(new HomeTabMusicFragment(), "Music", R.drawable.ic_home);

        if (Preferences.isPodcastSectionVisible())
            pager.addFragment(new HomeTabPodcastFragment(), "Podcast", R.drawable.ic_graphic_eq);

        if (Preferences.isRadioSectionVisible())
            pager.addFragment(new HomeTabRadioFragment(), "Radio", R.drawable.ic_play_for_work);

        bind.homeViewPager.setAdapter(pager);
        bind.homeViewPager.setOffscreenPageLimit(3);
        bind.homeViewPager.setUserInputEnabled(false);

        isTabLayoutEnabled = pager.getItemCount() > 1;
        tabLayout.setVisibility(isTabLayoutEnabled ? View.VISIBLE : View.GONE);

        new TabLayoutMediator(tabLayout, bind.homeViewPager,
                (tab, position) -> {
                    tab.setText(pager.getPageTitle(position));
                    // tab.setIcon(pager.getPageIcon(position));
                }
        ).attach();
    }
}
