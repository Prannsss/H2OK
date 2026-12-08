package com.h2ok.prannsss.app.notifications;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.h2ok.prannsss.app.R;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/** Posts an {@link AlertMessage} as a system notification that opens the right screen when tapped. */
@Singleton
public final class SystemAlertSink implements AlertSink {

    private final Context context;

    /**
     * Creates the sink.
     *
     * @param context the application context, required
     */
    @Inject
    public SystemAlertSink(@NonNull @ApplicationContext Context context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @SuppressLint("MissingPermission") // hasPermission() checks POST_NOTIFICATIONS where it exists (Android 13+).
    @Override
    public void post(@NonNull AlertMessage message) {
        Objects.requireNonNull(message, "message");
        if (!hasPermission()) {
            return;
        }
        PendingIntent open = PendingIntent.getActivity(context, message.getNotificationId(),
                NotificationIntents.forAlert(context, message),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context,
                message.getChannel().getId())
                .setSmallIcon(R.drawable.ic_stat_h2ok)
                .setContentTitle(message.getTitle())
                .setContentText(message.getBody())
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message.getBody()))
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_SOUND)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open);
        NotificationManagerCompat.from(context).notify(message.getNotificationId(), builder.build());
    }

    private boolean hasPermission() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }
}
