package com.h2ok.prannsss.app.live;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.ServiceCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.live.LiveSummary;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.notifications.AlertSink;
import com.h2ok.prannsss.app.notifications.AlertTexts;
import com.h2ok.prannsss.app.notifications.PostingPermission;

import dagger.Lazy;
import dagger.hilt.android.AndroidEntryPoint;

import java.util.List;

import javax.inject.Inject;

/**
 * The owner's "Station is live" foreground service, like a music player's notification but closable.
 * While it runs it keeps one listener on the owner's order queue, shows an ongoing notification with
 * the counts, and raises the "New order" alert for each order that arrives after it started. Once a
 * minute it asks {@link StationLiveController} whether it should still run, which ends it at closing
 * time, on sign-out and when the owner switched it off.
 *
 * <p>Started only by {@link SystemLiveServiceLauncher} while the app is on screen. It is not sticky:
 * if the system kills the app the service is not restarted from the background, and push covers the
 * owner until the app is opened again.
 */
@AndroidEntryPoint
public class StationLiveService extends Service {

    private static final String TAG = "StationLive";
    private static final long CHECK_INTERVAL_MS = 60_000L;

    @Inject
    OrderRepository orders;

    @Inject
    AuthRepository auth;

    @Inject
    AlertSink sink;

    @Inject
    PostingPermission permission;

    @Inject
    AlertTexts texts;

    @Inject
    StationLiveRunState runState;

    @Inject
    Lazy<StationLiveController> controller;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable check = this::onCheck;
    private final Observer<Result<List<Order>>> queueObserver = this::onQueue;

    @Nullable
    private StationLiveSession session;
    @Nullable
    private LiveData<Result<List<Order>>> queueSource;
    private LiveSummary summary = LiveSummary.empty();
    private boolean foregroundStarted;

    @Override
    public void onCreate() {
        super.onCreate();
        StationLiveNotifications.ensureChannel(this);
        runState.setRunning(true);
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        // startForegroundService() gives only a few seconds to call startForeground(), so it comes first.
        if (!enterForeground()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (auth.currentUid() == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (session == null) {
            session = new StationLiveSession(sink, permission, texts);
            queueSource = orders.observeQueue();
            queueSource.observeForever(queueObserver);
            handler.postDelayed(check, CHECK_INTERVAL_MS);
        }
        return START_NOT_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(@Nullable Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(check);
        if (queueSource != null) {
            queueSource.removeObserver(queueObserver);
            queueSource = null;
        }
        session = null;
        runState.setRunning(false);
        super.onDestroy();
    }

    private boolean enterForeground() {
        Notification notification = StationLiveNotifications.build(this,
                LiveSummaryTexts.format(getResources(), summary));
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(this, StationLiveNotifications.NOTIFICATION_ID, notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(StationLiveNotifications.NOTIFICATION_ID, notification);
            }
            foregroundStarted = true;
            return true;
        } catch (IllegalStateException | SecurityException e) {
            // Android 12+ refuses a foreground start the app is not allowed to make; push covers the owner.
            Log.w(TAG, "Could not enter the foreground; the live service stops", e);
            return false;
        }
    }

    private void onQueue(Result<List<Order>> result) {
        if (session == null || !result.isSuccess() || result.getValue() == null) {
            return;
        }
        summary = session.onQueue(result.getValue());
        if (foregroundStarted) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.notify(StationLiveNotifications.NOTIFICATION_ID, StationLiveNotifications.build(this,
                    LiveSummaryTexts.format(getResources(), summary)));
        }
    }

    private void onCheck() {
        if (auth.currentUid() == null) {
            stopSelf();
            return;
        }
        // Stops this service (through the launcher) when it should no longer run, e.g. at closing time.
        controller.get().refresh();
        handler.postDelayed(check, CHECK_INTERVAL_MS);
    }
}
