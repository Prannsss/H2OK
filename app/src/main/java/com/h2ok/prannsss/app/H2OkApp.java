package com.h2ok.prannsss.app;

import android.app.Application;

import com.h2ok.prannsss.app.notifications.AppAlertCoordinator;
import com.h2ok.prannsss.app.notifications.NotificationChannels;
import com.h2ok.prannsss.app.notifications.OrderAlerts;

import dagger.Lazy;
import dagger.hilt.android.HiltAndroidApp;

import javax.inject.Inject;

/**
 * Application entry point. Hilt generates the dependency graph from here. At start it creates the
 * notification channels and begins watching the app's screens so that the live order alerts start
 * after sign-in and stop after sign-out.
 */
@HiltAndroidApp
public class H2OkApp extends Application {

    @Inject
    Lazy<OrderAlerts> orderAlerts;

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationChannels.createAll(this);
        new AppAlertCoordinator(orderAlerts).register(this);
    }
}
