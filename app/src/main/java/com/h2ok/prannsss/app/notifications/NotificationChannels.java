package com.h2ok.prannsss.app.notifications;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationChannelCompat;
import androidx.core.app.NotificationManagerCompat;

import java.util.Objects;

/** Creates the notification channels. Creating an existing channel is a harmless no-op. */
public final class NotificationChannels {

    private NotificationChannels() {
    }

    /**
     * Creates every channel of {@link NotificationChannelId}. Call it once when the app starts.
     *
     * @param context any context, required
     */
    public static void createAll(@NonNull Context context) {
        Objects.requireNonNull(context, "context");
        Context app = context.getApplicationContext();
        NotificationManagerCompat manager = NotificationManagerCompat.from(app);
        for (NotificationChannelId channel : NotificationChannelId.values()) {
            int importance = channel.isHighImportance()
                    ? NotificationManagerCompat.IMPORTANCE_HIGH
                    : NotificationManagerCompat.IMPORTANCE_DEFAULT;
            manager.createNotificationChannel(new NotificationChannelCompat.Builder(channel.getId(), importance)
                    .setName(app.getString(channel.getNameRes()))
                    .setDescription(app.getString(channel.getDescriptionRes()))
                    .build());
        }
    }
}
