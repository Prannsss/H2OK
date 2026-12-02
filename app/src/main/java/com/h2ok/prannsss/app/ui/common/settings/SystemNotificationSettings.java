package com.h2ok.prannsss.app.ui.common.settings;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

import androidx.annotation.NonNull;

import java.util.Objects;

/** Builds the intent that opens Android's own notification settings for this app. */
public final class SystemNotificationSettings {

    private SystemNotificationSettings() {
    }

    /**
     * Returns the intent for the app's system notification settings.
     *
     * @param context any context, required
     * @return an intent to start from an activity
     */
    @NonNull
    public static Intent intent(@NonNull Context context) {
        Objects.requireNonNull(context, "context");
        return new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName());
    }
}
