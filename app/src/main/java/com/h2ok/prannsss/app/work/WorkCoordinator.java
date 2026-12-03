package com.h2ok.prannsss.app.work;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.notifications.NotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationType;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Decides when the schedule jobs are queued and cancelled. It is told whenever one of the app's
 * screens starts ({@code AppAlertCoordinator}):
 * <ul>
 *   <li>signed in, new user: queue the daily run and run once now (both roles);</li>
 *   <li>signed in, same user: run once now again, at most every {@link #APP_OPEN_PAUSE};</li>
 *   <li>signed out: cancel everything (once, until someone signs in).</li>
 * </ul>
 */
@Singleton
public final class WorkCoordinator {

    /** How long after one app-open run the next screen start does not queue another. */
    public static final Duration APP_OPEN_PAUSE = Duration.ofMinutes(10);

    private final AuthRepository auth;
    private final JobScheduler scheduler;
    private final Clock clock;
    private final NotificationPrefs prefs;

    @Nullable
    private String queuedFor;
    @Nullable
    private Instant lastRun;
    private boolean cancelled;

    /**
     * Creates the coordinator.
     *
     * @param auth tells who is signed in
     * @param scheduler queues and cancels the jobs
     * @param clock the current time
     * @param prefs the notification switches, for the delivery reminders
     */
    @Inject
    public WorkCoordinator(@NonNull AuthRepository auth, @NonNull JobScheduler scheduler, @NonNull Clock clock,
            @NonNull NotificationPrefs prefs) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.prefs = Objects.requireNonNull(prefs, "prefs");
    }

    /** Call when an app screen starts. Cheap; safe to call often. */
    @MainThread
    public void onAppScreenStarted() {
        String uid = auth.currentUid();
        if (uid == null) {
            if (!cancelled) {
                scheduler.cancelAll();
                cancelled = true;
            }
            queuedFor = null;
            lastRun = null;
            return;
        }
        cancelled = false;
        Instant now = clock.instant();
        if (!uid.equals(queuedFor)) {
            scheduler.enqueueDaily();
            queuedFor = uid;
            runNow(now);
        } else if (lastRun == null || Duration.between(lastRun, now).compareTo(APP_OPEN_PAUSE) >= 0) {
            runNow(now);
        }
    }

    /**
     * Call when a notification switch changed: cancels the delivery-reminder work when Delivery
     * reminders are off, plans it again when they are on. The order-creation jobs are never touched.
     */
    @MainThread
    public void onNotificationPrefsChanged() {
        if (auth.currentUid() == null) {
            return;
        }
        if (prefs.isAllowed(NotificationType.DELIVERY_REMINDERS)) {
            scheduler.planReminders();
        } else {
            scheduler.cancelReminders();
        }
    }

    private void runNow(Instant now) {
        scheduler.runNow();
        lastRun = now;
    }
}
