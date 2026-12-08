package com.h2ok.prannsss.app.live;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationChannelCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.AlertTarget;
import com.h2ok.prannsss.app.notifications.NotificationChannelId;
import com.h2ok.prannsss.app.notifications.NotificationIntents;

import java.util.Objects;

/** Builds the ongoing "Station is live" notification and owns its low-importance channel. */
public final class StationLiveNotifications {

    /** The notification id of the ongoing notification. */
    public static final int NOTIFICATION_ID = 7001;

    /** The channel id; Android stores it, so it never changes. */
    public static final String CHANNEL_ID = "station_live";

    private static final int REQUEST_OPEN = 1;
    private static final int REQUEST_STOP = 2;
    private static final int REQUEST_DISMISSED = 3;

    private StationLiveNotifications() {
    }

    /**
     * Creates the channel (a harmless no-op when it exists). It must exist before the foreground
     * notification is posted, or the phone throws.
     *
     * @param context any context, required
     */
    public static void ensureChannel(@NonNull Context context) {
        Context app = Objects.requireNonNull(context, "context").getApplicationContext();
        NotificationManagerCompat.from(app).createNotificationChannel(
                new NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
                        .setName(app.getString(R.string.channel_station_live_name))
                        .setDescription(app.getString(R.string.channel_station_live_description))
                        .setShowBadge(false)
                        .build());
    }

    /**
     * Builds the notification.
     *
     * @param context any context, required
     * @param summaryText the one-line summary, required
     * @return the ongoing notification with Open and Stop for today
     */
    @NonNull
    public static Notification build(@NonNull Context context, @NonNull String summaryText) {
        Context app = Objects.requireNonNull(context, "context").getApplicationContext();
        Objects.requireNonNull(summaryText, "summaryText");
        PendingIntent open = PendingIntent.getActivity(app, REQUEST_OPEN, openIntent(app),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop = stopIntent(app, REQUEST_STOP);
        return new NotificationCompat.Builder(app, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_h2ok)
                .setContentTitle(app.getString(R.string.live_title))
                .setContentText(summaryText)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(summaryText))
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setContentIntent(open)
                // Android 14 lets the owner swipe a foreground notification away: treat it as "Stop for today".
                .setDeleteIntent(stopIntent(app, REQUEST_DISMISSED))
                .addAction(0, app.getString(R.string.live_action_open), open)
                .addAction(0, app.getString(R.string.live_action_stop_today), stop)
                .build();
    }

    private static Intent openIntent(Context context) {
        AlertMessage target = new AlertMessage(NotificationChannelId.ORDERS, AlertTarget.OWNER_ORDERS, null,
                "-", "-", NOTIFICATION_ID);
        return NotificationIntents.forAlert(context, target);
    }

    private static PendingIntent stopIntent(Context context, int requestCode) {
        Intent intent = new Intent(context, StationLiveStopReceiver.class)
                .setAction(StationLiveStopReceiver.ACTION_STOP_TODAY);
        return PendingIntent.getBroadcast(context, requestCode, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
