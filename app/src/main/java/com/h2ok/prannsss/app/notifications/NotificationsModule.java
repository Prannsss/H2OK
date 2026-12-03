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

    /** Binds the poster every alerter uses: the system poster behind the notification switches. */
    @Binds
    @Singleton
    abstract AlertSink bindAlertSink(FilteringAlertSink impl);

    /** Binds the notification switches. */
    @Binds
    @Singleton
    abstract NotificationPrefs bindNotificationPrefs(SharedPreferencesNotificationPrefs impl);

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
