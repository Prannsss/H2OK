package com.h2ok.prannsss.app.notifications;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.work.WorkCoordinator;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Keeps the background work in step with the notification switches: when a switch changes, the
 * low-stock and maintenance watchers and the delivery-reminder queue are told, so work for a kind that
 * was switched off is cancelled and work for a kind switched back on is queued again. The first value
 * seen is the starting point and changes nothing.
 */
@Singleton
public final class NotificationPrefsSync {

    private final NotificationPrefs prefs;
    private final LowStockWatcher lowStock;
    private final MaintenanceReminderWatcher maintenance;
    private final WorkCoordinator work;

    @Nullable
    private NotificationSettings last;
    private boolean started;

    private final Observer<NotificationSettings> observer = this::onSettings;

    /**
     * Creates the sync; nothing is observed until {@link #start}.
     *
     * @param prefs the notification switches
     * @param lowStock the owner's low-stock watcher
     * @param maintenance the owner's maintenance watcher
     * @param work the schedule jobs, for the buyer's delivery reminders
     */
    @Inject
    public NotificationPrefsSync(@NonNull NotificationPrefs prefs, @NonNull LowStockWatcher lowStock,
            @NonNull MaintenanceReminderWatcher maintenance, @NonNull WorkCoordinator work) {
        this.prefs = Objects.requireNonNull(prefs, "prefs");
        this.lowStock = Objects.requireNonNull(lowStock, "lowStock");
        this.maintenance = Objects.requireNonNull(maintenance, "maintenance");
        this.work = Objects.requireNonNull(work, "work");
    }

    /** Starts following the switches. Safe to call often; only the first call does anything. */
    @MainThread
    public void start() {
        if (started) {
            return;
        }
        started = true;
        prefs.observe().observeForever(observer);
    }

    private void onSettings(NotificationSettings settings) {
        NotificationSettings before = last;
        last = settings;
        if (before == null || before.equals(settings)) {
            return;
        }
        lowStock.onPreferencesChanged();
        maintenance.onPreferencesChanged();
        work.onNotificationPrefsChanged();
    }
}
