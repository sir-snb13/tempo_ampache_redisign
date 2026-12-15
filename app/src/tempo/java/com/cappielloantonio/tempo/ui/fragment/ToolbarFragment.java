package com.cappielloantonio.tempo.ui.fragment;

import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.media3.common.util.UnstableApi;

import com.cappielloantonio.tempo.R;
import com.cappielloantonio.tempo.databinding.FragmentToolbarBinding;
import com.cappielloantonio.tempo.ui.activity.MainActivity;
import com.google.android.gms.cast.framework.CastButtonFactory;
import com.google.android.material.appbar.AppBarLayout;

@UnstableApi
public class ToolbarFragment extends Fragment {
    private static final String TAG = "ToolbarFragment";

    private FragmentToolbarBinding bind;
    private MainActivity activity;
    private AppBarLayout.OnOffsetChangedListener offsetChangedListener;
    private boolean wasToolbarHidden = false;

    public ToolbarFragment() {
        // Required empty public constructor
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
    }

    @Override
    public void onCreateOptionsMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
        super.onCreateOptionsMenu(menu, inflater);
        inflater.inflate(R.menu.main_page_menu, menu);
        CastButtonFactory.setUpMediaRouteButton(requireContext(), menu, R.id.media_route_menu_item);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        activity = (MainActivity) getActivity();

        bind = FragmentToolbarBinding.inflate(inflater, container, false);
        View view = bind.getRoot();

        final View toolbarView = bind.toolbar;
        final int baseToolbarTopMargin = ((ViewGroup.MarginLayoutParams) toolbarView.getLayoutParams()).topMargin;
        ViewCompat.setOnApplyWindowInsetsListener(bind.appbar, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars());
            v.setPadding(v.getPaddingLeft(), 0, v.getPaddingRight(), 0);
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) toolbarView.getLayoutParams();
            int targetTopMargin = baseToolbarTopMargin + bars.top;
            if (lp.topMargin != targetTopMargin) {
                lp.topMargin = targetTopMargin;
                toolbarView.setLayoutParams(lp);
            }
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(bind.appbar);

        offsetChangedListener = (appBarLayout, verticalOffset) -> {
            int totalRange = appBarLayout.getTotalScrollRange();
            if (totalRange <= 0) return;

            float fraction = Math.min(1f, Math.abs(verticalOffset) / (float) totalRange);
            float visibleFraction = 1f - fraction;
            toolbarView.setAlpha(0.25f + 0.75f * visibleFraction);
            float scale = 0.96f + 0.04f * visibleFraction;
            toolbarView.setScaleX(scale);
            toolbarView.setScaleY(scale);

            if (fraction >= 0.95f) {
                wasToolbarHidden = true;
            } else if (wasToolbarHidden && fraction <= 0.15f) {
                wasToolbarHidden = false;
                toolbarView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            }
        };
        bind.appbar.addOnOffsetChangedListener(offsetChangedListener);

        return view;
    }

    @Override
    public void onDestroyView() {
        if (bind != null && offsetChangedListener != null) {
            bind.appbar.removeOnOffsetChangedListener(offsetChangedListener);
        }
        offsetChangedListener = null;
        super.onDestroyView();
        bind = null;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_search) {
            activity.navController.navigate(R.id.searchFragment);
            return true;
        } else if (item.getItemId() == R.id.action_settings) {
            activity.navController.navigate(R.id.settingsFragment);
            return true;
        }

        return false;
    }
}