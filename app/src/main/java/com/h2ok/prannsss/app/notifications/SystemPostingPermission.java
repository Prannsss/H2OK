package com.h2ok.prannsss.app.notifications;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationManagerCompat;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * {@link PostingPermission} backed by the system: false when the Android 13 permission was denied or
 * the user switched notifications off for the app.
 */
@Singleton
public final class SystemPostingPermission implements PostingPermission {

    private final Context context;

    /**
     * Creates the check.
     *
     * @param context the application context, required
     */
    @Inject
    public SystemPostingPermission(@NonNull @ApplicationContext Context context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @Override
    public boolean canPost() {
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }
}
