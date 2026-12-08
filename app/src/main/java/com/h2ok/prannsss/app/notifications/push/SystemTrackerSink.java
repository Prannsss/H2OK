package com.h2ok.prannsss.app.notifications.push;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Context;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.AlertTarget;
import com.h2ok.prannsss.app.notifications.NotificationChannelId;
import com.h2ok.prannsss.app.notifications.NotificationIntents;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * {@link TrackerSink} as a system notification: one per order, the same id every time so it updates
 * in place; a determinate progress bar; dismissible (not ongoing); alerts only the first time; a tap
 * opens the order's tracking screen. The final state removes itself after {@link #FINISHED_TIMEOUT_MILLIS}.
 */
@Singleton
public final class SystemTrackerSink implements TrackerSink {

    /** How long the final Delivered notification stays before the system removes it. */
    static final long FINISHED_TIMEOUT_MILLIS = TimeUnit.MINUTES.toMillis(10);

    private final Context context;

    /**
     * Creates the sink.
     *
     * @param context the application context, required
     */
    @Inject
    public SystemTrackerSink(@NonNull @ApplicationContext Context context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @SuppressLint("MissingPermission") // The caller checks PostingPermission before showing.
    @Override
    public void show(@NonNull String orderId, @NonNull String title, @NonNull String body, int step,
            int totalSteps, boolean finished) {
        int id = BuyerOrderTracker.notificationId(orderId);
        AlertMessage tap = new AlertMessage(NotificationChannelId.ORDERS, AlertTarget.BUYER_TRACKING, orderId,
                title, body, id);
        PendingIntent open = PendingIntent.getActivity(context, id, NotificationIntents.forAlert(context, tap),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context,
                NotificationChannelId.ORDERS.getId())
                .setSmallIcon(R.drawable.ic_stat_h2ok)
                .setContentTitle(title)
                .setContentText(body)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setProgress(totalSteps, step, false)
                .setOnlyAlertOnce(true)
                .setOngoing(false)
                .setAutoCancel(true)
                .setContentIntent(open);
        if (finished) {
            builder.setTimeoutAfter(FINISHED_TIMEOUT_MILLIS);
        }
        NotificationManagerCompat.from(context).notify(id, builder.build());
    }

    @Override
    public void cancel(@NonNull String orderId) {
        NotificationManagerCompat.from(context).cancel(BuyerOrderTracker.notificationId(orderId));
    }
}
