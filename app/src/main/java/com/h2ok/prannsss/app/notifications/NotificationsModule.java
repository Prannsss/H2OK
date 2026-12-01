package com.h2ok.prannsss.app.notifications;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/** Binds the Android implementations behind the notification interfaces. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class NotificationsModule {

    /** Binds the system notification poster. */
    @Binds
    @Singleton
    abstract AlertSink bindAlertSink(SystemAlertSink impl);

    /** Binds the system permission check. */
    @Binds
    @Singleton
    abstract PostingPermission bindPostingPermission(SystemPostingPermission impl);

    /** Binds the resource-backed alert texts. */
    @Binds
    @Singleton
    abstract AlertTexts bindAlertTexts(ResourceAlertTexts impl);

    /** Binds the per-phone "permission card answered" flag. */
    @Binds
    @Singleton
    abstract NotificationPermissionPrefs bindPermissionPrefs(SharedPreferencesNotificationPermissionPrefs impl);
}
