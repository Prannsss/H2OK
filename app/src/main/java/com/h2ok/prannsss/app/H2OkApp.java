package com.h2ok.prannsss.app;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.hilt.work.HiltWorkerFactory;
import androidx.work.Configuration;

import com.h2ok.prannsss.app.live.StationLiveController;
import com.h2ok.prannsss.app.notifications.AppAlertCoordinator;
import com.h2ok.prannsss.app.notifications.NotificationChannels;
import com.h2ok.prannsss.app.notifications.NotificationPrefsMirrorSync;
import com.h2ok.prannsss.app.notifications.NotificationPrefsSync;
import com.h2ok.prannsss.app.notifications.LowStockWatcher;
import com.h2ok.prannsss.app.notifications.MaintenanceReminderWatcher;
import com.h2ok.prannsss.app.notifications.OrderAlerts;
import com.h2ok.prannsss.app.notifications.push.PushTokenSync;
import com.h2ok.prannsss.app.ui.common.appearance.AppCompatThemeApplier;
import com.h2ok.prannsss.app.work.WorkCoordinator;

import dagger.Lazy;
import dagger.hilt.android.HiltAndroidApp;

import javax.inject.Inject;

/**
 * Application entry point. Hilt generates the dependency graph from here. At start it applies the
 * saved theme (light or dark, and Dynamic color), creates the notification channels and begins
 * watching the app's screens so that the live order alerts and the owner's low-stock watch start after
 * sign-in and stop after sign-out, and the schedule jobs are queued after sign-in and cancelled after
 * sign-out. It also gives WorkManager the Hilt worker factory (WorkManager starts on demand, the
 * default initializer is removed in the manifest).
 */
@HiltAndroidApp
public class H2OkApp extends Application implements Configuration.Provider {

    @Inject
    Lazy<OrderAlerts> orderAlerts;

    @Inject
    Lazy<WorkCoordinator> workCoordinator;

    @Inject
    Lazy<LowStockWatcher> lowStockWatcher;

    @Inject
    Lazy<MaintenanceReminderWatcher> maintenanceReminderWatcher;

    @Inject
    Lazy<NotificationPrefsSync> notificationPrefsSync;

    @Inject
    Lazy<NotificationPrefsMirrorSync> notificationPrefsMirrorSync;

    @Inject
    Lazy<PushTokenSync> pushTokenSync;

    @Inject
    Lazy<StationLiveController> stationLiveController;

    @Inject
    AppCompatThemeApplier themeApplier;

    @Inject
    HiltWorkerFactory workerFactory;

    @Override
    public void onCreate() {
        if (BuildConfig.DEBUG) {
            // Logging only: shows main-thread disk and network work and leaks in the debug build.
            DebugStrictMode.enable();
        }
        super.onCreate();
        themeApplier.start(this);
        NotificationChannels.createAll(this);
        new AppAlertCoordinator(orderAlerts, () -> {
            workCoordinator.get().onAppScreenStarted();
            lowStockWatcher.get().refresh();
            maintenanceReminderWatcher.get().refresh();
            notificationPrefsSync.get().start();
            notificationPrefsMirrorSync.get().start();
            pushTokenSync.get().start();
            // Posted: the process counts as "on screen" only once this screen start is fully dispatched.
            new Handler(Looper.getMainLooper()).post(() -> stationLiveController.get().refresh());
        }).register(this);
    }

    @NonNull
    @Override
    public Configuration getWorkManagerConfiguration() {
        return new Configuration.Builder().setWorkerFactory(workerFactory).build();
    }
}
