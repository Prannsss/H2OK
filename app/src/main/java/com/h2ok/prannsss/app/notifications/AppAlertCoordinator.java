package com.h2ok.prannsss.app.notifications;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ProcessLifecycleOwner;
import androidx.navigation.NavBackStackEntry;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.LauncherActivity;
import com.h2ok.prannsss.app.ui.auth.AuthActivity;
import com.h2ok.prannsss.app.ui.buyer.BuyerActivity;
import com.h2ok.prannsss.app.ui.buyer.orders.OrderTrackingViewModel;
import com.h2ok.prannsss.app.ui.owner.OwnerActivity;

import dagger.Lazy;

import java.lang.ref.WeakReference;
import java.util.Objects;

/**
 * Connects {@link OrderAlerts} to the app's lifecycle without touching the activities: whenever
 * one of the app's own screens starts, the alerts are refreshed, so they start after sign-in
 * (the buyer or owner shell opens) and stop after sign-out (the sign-in screen opens). It also tells
 * the alerts, through {@link ViewingProbe}, whether the app is in front on an order's tracking screen,
 * using {@link ProcessLifecycleOwner} for the foreground state.
 *
 * <p>Only the app's own screens trigger a refresh; the dependencies are created lazily on the first
 * one, so plain test activities never build the Firebase-backed graph.
 */
public final class AppAlertCoordinator implements Application.ActivityLifecycleCallbacks, ViewingProbe {

    private final Lazy<OrderAlerts> alerts;
    private final Runnable onAppScreenStarted;
    @Nullable
    private WeakReference<Activity> resumed;

    /**
     * Creates the coordinator.
     *
     * @param alerts the alerts to refresh, created on first use, required
     */
    public AppAlertCoordinator(@NonNull Lazy<OrderAlerts> alerts) {
        this(alerts, () -> { });
    }

    /**
     * Creates the coordinator with an extra step for every app screen start (the schedule jobs).
     *
     * @param alerts the alerts to refresh, created on first use, required
     * @param onAppScreenStarted runs after the alerts are refreshed, on the main thread, required
     */
    public AppAlertCoordinator(@NonNull Lazy<OrderAlerts> alerts, @NonNull Runnable onAppScreenStarted) {
        this.alerts = Objects.requireNonNull(alerts, "alerts");
        this.onAppScreenStarted = Objects.requireNonNull(onAppScreenStarted, "onAppScreenStarted");
    }

    /**
     * Starts watching the app's screens.
     *
     * @param application the application, required
     */
    public void register(@NonNull Application application) {
        Objects.requireNonNull(application, "application").registerActivityLifecycleCallbacks(this);
    }

    @Override
    public boolean isViewingOrder(@NonNull String orderId) {
        Activity activity = resumed == null ? null : resumed.get();
        if (!(activity instanceof BuyerActivity) || !isForeground()) {
            return false;
        }
        NavController controller = Navigation.findNavController(activity, R.id.buyerNavHost);
        NavBackStackEntry entry = controller.getCurrentBackStackEntry();
        if (entry == null || entry.getDestination().getId() != R.id.orderTrackingFragment) {
            return false;
        }
        Bundle args = entry.getArguments();
        return args != null && orderId.equals(args.getString(OrderTrackingViewModel.ARG_ORDER_ID));
    }

    private static boolean isForeground() {
        return ProcessLifecycleOwner.get().getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED);
    }

    private static boolean isAppScreen(Activity activity) {
        return activity instanceof BuyerActivity || activity instanceof OwnerActivity
                || activity instanceof AuthActivity || activity instanceof LauncherActivity;
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
        if (isAppScreen(activity)) {
            alerts.get().refresh(this);
            onAppScreenStarted.run();
        }
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
        resumed = new WeakReference<>(activity);
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) {
        if (resumed != null && resumed.get() == activity) {
            resumed = null;
        }
    }

    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {
        // Nothing to do: only start and resume matter.
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
        // Nothing to do: the alerts keep running in the background.
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {
        // Nothing to save.
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
        // Nothing to do.
    }
}
