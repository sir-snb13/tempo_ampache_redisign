package com.cappielloantonio.tempo.ui.activity;

import android.content.Context;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.cappielloantonio.tempo.App;
import com.cappielloantonio.tempo.BuildConfig;
import com.cappielloantonio.tempo.R;
import com.cappielloantonio.tempo.broadcast.receiver.ConnectivityStatusBroadcastReceiver;
import com.cappielloantonio.tempo.databinding.ActivityMainBinding;
import com.cappielloantonio.tempo.github.utils.UpdateUtil;
import com.cappielloantonio.tempo.service.MediaManager;
import com.cappielloantonio.tempo.ui.activity.base.BaseActivity;
import com.cappielloantonio.tempo.ui.dialog.ConnectionAlertDialog;
import com.cappielloantonio.tempo.ui.dialog.GithubTempoUpdateDialog;
import com.cappielloantonio.tempo.ui.dialog.ServerUnreachableDialog;
import com.cappielloantonio.tempo.ui.fragment.PlayerBottomSheetFragment;
import com.cappielloantonio.tempo.util.Constants;
import com.cappielloantonio.tempo.util.Preferences;
import com.cappielloantonio.tempo.viewmodel.MainViewModel;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.color.DynamicColors;
import com.google.common.util.concurrent.MoreExecutors;

import java.util.Objects;
import java.util.concurrent.ExecutionException;

@UnstableApi
public class MainActivity extends BaseActivity {
    private static final String TAG = "MainActivityLogs";

    public ActivityMainBinding bind;
    private MainViewModel mainViewModel;

    private FragmentManager fragmentManager;
    private NavHostFragment navHostFragment;
    private BottomNavigationView bottomNavigationView;
    public NavController navController;
    private BottomSheetBehavior bottomSheetBehavior;

    ConnectivityStatusBroadcastReceiver connectivityStatusBroadcastReceiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        DynamicColors.applyToActivityIfAvailable(this);

        super.onCreate(savedInstanceState);

        bind = ActivityMainBinding.inflate(getLayoutInflater());
        View view = bind.getRoot();
        setContentView(view);

        setupEdgeToEdge();

        mainViewModel = new ViewModelProvider(this).get(MainViewModel.class);

        connectivityStatusBroadcastReceiver = new ConnectivityStatusBroadcastReceiver(this);
        connectivityStatusReceiverManager(true);

        init();
        checkConnectionType();
        getOpenSubsonicExtensions();
        checkTempoUpdate();
    }

    @Override
    protected void onStart() {
        super.onStart();
        initService();
    }

    @Override
    protected void onResume() {
        super.onResume();
        pingServer();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        connectivityStatusReceiverManager(false);
        bind = null;
    }

    @Override
    public void onBackPressed() {
        if (bottomSheetBehavior.getState() == BottomSheetBehavior.STATE_EXPANDED)
            collapseBottomSheetDelayed();
        else
            super.onBackPressed();
    }

    private int navBarInsetBottom = 0;

    private void setupEdgeToEdge() {
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getWindow().setNavigationBarContrastEnforced(false);
            getWindow().setStatusBarContrastEnforced(false);
        }

        boolean isNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat insetsController = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (insetsController != null) {
            insetsController.setAppearanceLightStatusBars(!isNight);
            insetsController.setAppearanceLightNavigationBars(!isNight);
        }

        int baseNavBottomMargin = (int) (10 * getResources().getDisplayMetrics().density);
        int basePeekHeight = getResources().getDimensionPixelSize(R.dimen.bottom_sheet_behavior_peek_height);

        ViewCompat.setOnApplyWindowInsetsListener(bind.drawerLayout, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            navBarInsetBottom = bars.bottom;

            // Telegram-style subtle translucent gradient behind status bar; content scrolls all the way to top!
            ViewGroup.LayoutParams scrimParams = bind.statusBarScrim.getLayoutParams();
            scrimParams.height = bars.top + (int) (8 * getResources().getDisplayMetrics().density);
            bind.statusBarScrim.setLayoutParams(scrimParams);

            // Float bottom nav cleanly above 100% transparent gesture bar
            ViewGroup.MarginLayoutParams navParams = (ViewGroup.MarginLayoutParams) bind.bottomNavigation.getLayoutParams();
            navParams.bottomMargin = baseNavBottomMargin + bars.bottom;
            bind.bottomNavigation.setLayoutParams(navParams);

            // Keep mini-player floating right above compact bottom nav
            if (bottomSheetBehavior != null) {
                bottomSheetBehavior.setPeekHeight(basePeekHeight + bars.bottom);
            }

            return windowInsets;
        });
    }

    public void init() {
        fragmentManager = getSupportFragmentManager();

        initBottomSheet();
        initNavigation();

        if (Preferences.getPassword() != null || (Preferences.getToken() != null && Preferences.getSalt() != null)) {
            goFromLogin();
        } else {
            goToLogin();
        }
    }

    // BOTTOM SHEET/NAVIGATION
    private void initBottomSheet() {
        bottomSheetBehavior = BottomSheetBehavior.from(findViewById(R.id.player_bottom_sheet));
        bottomSheetBehavior.setFitToContents(true);
        bottomSheetBehavior.setSkipCollapsed(false);
        bottomSheetBehavior.setDraggable(true);
        bottomSheetBehavior.addBottomSheetCallback(bottomSheetCallback);
        fragmentManager.beginTransaction().replace(R.id.player_bottom_sheet, new PlayerBottomSheetFragment(), "PlayerBottomSheet").commit();

        checkBottomSheetAfterStateChanged();
    }

    public void setBottomSheetInPeek(Boolean isVisible) {
        if (isVisible) {
            bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
        } else {
            bottomSheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN);
        }
    }

    public void setBottomSheetVisibility(boolean visibility) {
        if (visibility) {
            findViewById(R.id.player_bottom_sheet).setVisibility(View.VISIBLE);
        } else {
            findViewById(R.id.player_bottom_sheet).setVisibility(View.GONE);
        }
    }

    private void checkBottomSheetAfterStateChanged() {
        final Handler handler = new Handler();
        final Runnable runnable = () -> setBottomSheetInPeek(mainViewModel.isQueueLoaded());
        handler.postDelayed(runnable, 100);
    }

    public void collapseBottomSheetDelayed() {
        final Handler handler = new Handler();
        final Runnable runnable = () -> bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
        handler.postDelayed(runnable, 100);
    }

    public void collapseBottomSheet() {
        bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
    }

    public boolean isBottomSheetExpanded() {
        return bottomSheetBehavior != null && bottomSheetBehavior.getState() == BottomSheetBehavior.STATE_EXPANDED;
    }

    public void expandBottomSheet() {
        bottomSheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    public void setBottomSheetDraggableState(Boolean isDraggable) {
        bottomSheetBehavior.setDraggable(isDraggable);
    }

    private int lastBottomSheetState = BottomSheetBehavior.STATE_HIDDEN;

    private final BottomSheetBehavior.BottomSheetCallback bottomSheetCallback =
            new BottomSheetBehavior.BottomSheetCallback() {
                int navigationHeight;

                @Override
                public void onStateChanged(@NonNull View view, int state) {
                    PlayerBottomSheetFragment playerBottomSheetFragment = (PlayerBottomSheetFragment) getSupportFragmentManager().findFragmentByTag("PlayerBottomSheet");

                    switch (state) {
                        case BottomSheetBehavior.STATE_HIDDEN:
                            resetMusicSession();
                            break;
                        case BottomSheetBehavior.STATE_COLLAPSED:
                            if (lastBottomSheetState == BottomSheetBehavior.STATE_EXPANDED) {
                                view.performHapticFeedback(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                                        ? HapticFeedbackConstants.GESTURE_END
                                        : HapticFeedbackConstants.VIRTUAL_KEY);
                            }
                            bottomSheetBehavior.setDraggable(true);
                            if (playerBottomSheetFragment != null) {
                                playerBottomSheetFragment.goBackToFirstPage();
                                animateBottomSheet(0f);
                            }
                            bind.bottomNavigation.setTranslationY(0f);
                            bind.bottomNavigation.setAlpha(1f);
                            break;
                        case BottomSheetBehavior.STATE_EXPANDED:
                            if (lastBottomSheetState != BottomSheetBehavior.STATE_EXPANDED) {
                                view.performHapticFeedback(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                                        ? HapticFeedbackConstants.GESTURE_END
                                        : HapticFeedbackConstants.VIRTUAL_KEY);
                            }
                            if (playerBottomSheetFragment != null) {
                                animateBottomSheet(1f);
                            }
                            break;
                        case BottomSheetBehavior.STATE_HALF_EXPANDED:
                            bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
                            break;
                        case BottomSheetBehavior.STATE_SETTLING:
                        case BottomSheetBehavior.STATE_DRAGGING:
                            break;
                    }

                    if (state == BottomSheetBehavior.STATE_EXPANDED
                            || state == BottomSheetBehavior.STATE_COLLAPSED
                            || state == BottomSheetBehavior.STATE_HIDDEN) {
                        lastBottomSheetState = state;
                    }
                }

                @Override
                public void onSlide(@NonNull View view, float slideOffset) {
                    animateBottomSheet(slideOffset);
                    animateBottomNavigation(slideOffset, navigationHeight);
                }
            };

    private void animateBottomSheet(float slideOffset) {
        PlayerBottomSheetFragment playerBottomSheetFragment = (PlayerBottomSheetFragment) getSupportFragmentManager().findFragmentByTag("PlayerBottomSheet");
        if (playerBottomSheetFragment != null) {
            float clampedOffset = Math.max(0.0f, Math.min(1.0f, slideOffset));

            float headerFade = Math.max(0.0f, Math.min(1.0f, clampedOffset / 0.25f));
            View header = playerBottomSheetFragment.getPlayerHeader();
            if (header != null) {
                header.setAlpha(1.0f - headerFade);
                boolean headerVisible = headerFade <= 0.99f;
                header.setVisibility(headerVisible ? View.VISIBLE : View.INVISIBLE);
                header.setClickable(headerVisible);
            }

            View body = playerBottomSheetFragment.getPlayerBody();
            if (body != null) {
                float bodyFade = Math.max(0.0f, Math.min(1.0f, (clampedOffset - 0.04f) / 0.30f));
                body.setAlpha(bodyFade);
                body.setVisibility(clampedOffset <= 0.005f ? View.INVISIBLE : View.VISIBLE);
            }
        }
    }

    private void animateBottomNavigation(float slideOffset, int navigationHeight) {
        if (slideOffset < 0) return;

        if (navigationHeight == 0) {
            int bottomMargin = (int) (14 * getResources().getDisplayMetrics().density) + navBarInsetBottom;
            navigationHeight = bind.bottomNavigation.getHeight() + bottomMargin;
        }

        float slideY = navigationHeight * Math.min(1.0f, slideOffset * 1.4f);

        bind.bottomNavigation.setTranslationY(slideY);
        bind.bottomNavigation.setAlpha(Math.max(0.0f, 1.0f - slideOffset * 2.0f));
    }

    private void initNavigation() {
        bottomNavigationView = findViewById(R.id.bottom_navigation);
        bottomNavigationView.setClipToOutline(true);
        // Prevent BottomNavigationView from adding its own internal bottom system bar padding (we float it via margin)
        ViewCompat.setOnApplyWindowInsetsListener(bottomNavigationView, (v, insets) -> insets);
        navHostFragment = (NavHostFragment) fragmentManager.findFragmentById(R.id.nav_host_fragment);
        navController = Objects.requireNonNull(navHostFragment).getNavController();

        /*
         * In questo modo intercetto il cambio schermata tramite navbar e se il bottom sheet è aperto,
         * lo chiudo
         */
        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            if (bottomSheetBehavior.getState() == BottomSheetBehavior.STATE_EXPANDED && (
                    destination.getId() == R.id.homeFragment ||
                            destination.getId() == R.id.libraryFragment ||
                            destination.getId() == R.id.downloadFragment)
            ) {
                bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
            }
        });

        NavigationUI.setupWithNavController(bottomNavigationView, navController);
        bottomNavigationView.setOnItemSelectedListener(item -> {
            bottomNavigationView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            View itemView = bottomNavigationView.findViewById(item.getItemId());
            if (itemView != null) {
                itemView.animate().cancel();
                itemView.setScaleX(0.88f);
                itemView.setScaleY(0.88f);
                itemView.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(180)
                        .setInterpolator(new OvershootInterpolator(2.2f))
                        .start();
            }
            return NavigationUI.onNavDestinationSelected(item, navController);
        });
    }

    public void setBottomNavigationBarVisibility(boolean visibility) {
        if (visibility) {
            bottomNavigationView.setVisibility(View.VISIBLE);
        } else {
            bottomNavigationView.setVisibility(View.GONE);
        }
    }

    private void initService() {
        MediaManager.check(getMediaBrowserListenableFuture());

        getMediaBrowserListenableFuture().addListener(() -> {
            try {
                getMediaBrowserListenableFuture().get().addListener(new Player.Listener() {
                    @Override
                    public void onIsPlayingChanged(boolean isPlaying) {
                        if (isPlaying && bottomSheetBehavior.getState() == BottomSheetBehavior.STATE_HIDDEN) {
                            setBottomSheetInPeek(true);
                        }
                    }
                });
            } catch (ExecutionException | InterruptedException e) {
                e.printStackTrace();
            }
        }, MoreExecutors.directExecutor());
    }

    private void goToLogin() {
        bottomSheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN);
        setBottomNavigationBarVisibility(false);
        setBottomSheetVisibility(false);

        if (navController.getCurrentDestination() == null) return;
        int currentId = navController.getCurrentDestination().getId();
        if (currentId == R.id.landingFragment) {
            navController.navigate(R.id.action_landingFragment_to_loginFragment);
        } else if (currentId == R.id.settingsFragment) {
            navController.navigate(R.id.action_settingsFragment_to_loginFragment);
        } else if (currentId == R.id.homeFragment) {
            navController.navigate(R.id.action_homeFragment_to_loginFragment);
        }
    }

    private void goToHome() {
        bottomNavigationView.setVisibility(View.VISIBLE);

        if (navController.getCurrentDestination() == null) return;
        int currentId = navController.getCurrentDestination().getId();
        if (currentId == R.id.landingFragment) {
            navController.navigate(R.id.action_landingFragment_to_homeFragment);
        } else if (currentId == R.id.loginFragment) {
            navController.navigate(R.id.action_loginFragment_to_homeFragment);
        }
    }

    public void goFromLogin() {
        setBottomSheetInPeek(mainViewModel.isQueueLoaded());
        goToHome();
    }

    public void quit() {
        resetUserSession();
        resetMusicSession();
        resetViewModel();
        goToLogin();
    }

    private void resetUserSession() {
        Preferences.setServerId(null);
        Preferences.setSalt(null);
        Preferences.setToken(null);
        Preferences.setPassword(null);
        Preferences.setServer(null);
        Preferences.setLocalAddress(null);
        Preferences.setUser(null);

        // TODO Enter all settings to be reset
        Preferences.setOpenSubsonic(false);
        Preferences.setPlaybackSpeed(Constants.MEDIA_PLAYBACK_SPEED_100);
        Preferences.setSkipSilenceMode(false);
        Preferences.setDataSavingMode(false);
        Preferences.setStarredSyncEnabled(false);
    }

    private void resetMusicSession() {
        MediaManager.reset(getMediaBrowserListenableFuture());
    }

    private void hideMusicSession() {
        MediaManager.hide(getMediaBrowserListenableFuture());
    }

    private void resetViewModel() {
        // Avoid calling getViewModelStore().clear() on an active Activity because it destroys NavControllerViewModel
    }

    // CONNECTION
    private void connectivityStatusReceiverManager(boolean isActive) {
        if (isActive) {
            IntentFilter filter = new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION);
            androidx.core.content.ContextCompat.registerReceiver(
                    this,
                    connectivityStatusBroadcastReceiver,
                    filter,
                    androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
            );
        } else {
            try {
                unregisterReceiver(connectivityStatusBroadcastReceiver);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private void pingServer() {
        if (Preferences.getToken() == null) return;

        if (Preferences.isInUseServerAddressLocal()) {
            androidx.lifecycle.LiveData<com.cappielloantonio.tempo.subsonic.models.SubsonicResponse> pingLive = mainViewModel.ping();
            pingLive.observe(this, new androidx.lifecycle.Observer<com.cappielloantonio.tempo.subsonic.models.SubsonicResponse>() {
                @Override
                public void onChanged(com.cappielloantonio.tempo.subsonic.models.SubsonicResponse subsonicResponse) {
                    pingLive.removeObserver(this);
                    if (subsonicResponse == null) {
                        Preferences.setServerSwitchableTimer();
                        Preferences.switchInUseServerAddress();
                        App.refreshSubsonicClient();
                        pingServer();
                    } else {
                        Preferences.setOpenSubsonic(subsonicResponse.getOpenSubsonic() != null && subsonicResponse.getOpenSubsonic());
                    }
                }
            });
        } else {
            if (Preferences.isServerSwitchable()) {
                Preferences.setServerSwitchableTimer();
                Preferences.switchInUseServerAddress();
                App.refreshSubsonicClient();
                pingServer();
            } else {
                androidx.lifecycle.LiveData<com.cappielloantonio.tempo.subsonic.models.SubsonicResponse> pingLive = mainViewModel.ping();
                pingLive.observe(this, new androidx.lifecycle.Observer<com.cappielloantonio.tempo.subsonic.models.SubsonicResponse>() {
                    @Override
                    public void onChanged(com.cappielloantonio.tempo.subsonic.models.SubsonicResponse subsonicResponse) {
                        pingLive.removeObserver(this);
                        if (subsonicResponse == null) {
                            if (Preferences.showServerUnreachableDialog()
                                    && !isFinishing()
                                    && !getSupportFragmentManager().isStateSaved()) {
                                ServerUnreachableDialog dialog = new ServerUnreachableDialog();
                                dialog.show(getSupportFragmentManager(), null);
                            }
                        } else {
                            Preferences.setOpenSubsonic(subsonicResponse.getOpenSubsonic() != null && subsonicResponse.getOpenSubsonic());
                        }
                    }
                });
            }
        }
    }

    private void getOpenSubsonicExtensions() {
        if (Preferences.getToken() != null) {
            mainViewModel.getOpenSubsonicExtensions().observe(this, openSubsonicExtensions -> {
                if (openSubsonicExtensions != null) {
                    Preferences.setOpenSubsonicExtensions(openSubsonicExtensions);
                }
            });
        }
    }

    private void checkTempoUpdate() {
        if (BuildConfig.FLAVOR.equals("tempo") && Preferences.showTempoUpdateDialog()) {
            mainViewModel.checkTempoUpdate().observe(this, latestRelease -> {
                if (latestRelease != null && UpdateUtil.showUpdateDialog(latestRelease)) {
                    GithubTempoUpdateDialog dialog = new GithubTempoUpdateDialog(latestRelease);
                    dialog.show(getSupportFragmentManager(), null);
                }
            });
        }
    }

    private void checkConnectionType() {
        if (Preferences.isWifiOnly()) {
            ConnectivityManager connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo networkInfo = connectivityManager.getActiveNetworkInfo();

            if (networkInfo != null && networkInfo.getType() != ConnectivityManager.TYPE_WIFI) {
                ConnectionAlertDialog dialog = new ConnectionAlertDialog();
                dialog.show(getSupportFragmentManager(), null);
            }
        }
    }
}