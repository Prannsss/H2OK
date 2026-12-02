package com.h2ok.prannsss.app.notifications;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.MaintenanceRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.work.MaintenanceReminderScheduler;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * The owner side of the maintenance reminder while the app is running. {@link #refresh} is called
 * whenever an app screen starts: once the signed-in user is known to be the owner it watches the
 * tasks and queues the next reminder whenever they change (a task added, edited, deleted or marked
 * done); for a buyer, or when nobody is signed in, it watches nothing and cancels the queued
 * reminder. Buyers never schedule or receive the reminder.
 */
@Singleton
public final class MaintenanceReminderWatcher {

    private final AuthRepository auth;
    private final UserRepository users;
    private final MaintenanceRepository maintenance;
    private final MaintenanceReminderScheduler scheduler;
    private final NotificationPrefs prefs;

    @Nullable
    private String activeUid;
    private boolean owner;
    private boolean watching;
    private boolean cancelledForSwitch;
    private boolean cancelledWhileSignedOut;
    @Nullable
    private LiveData<Result<UserProfile>> profileSource;
    @Nullable
    private LiveData<Result<List<MaintenanceTask>>> tasksSource;

    private final Observer<Result<UserProfile>> profileObserver = this::onProfile;
    private final Observer<Result<List<MaintenanceTask>>> tasksObserver = this::onTasks;

    /**
     * Creates the watcher; nothing is observed until {@link #refresh}.
     *
     * @param auth tells who is signed in
     * @param users supplies the role
     * @param maintenance the maintenance tasks
     * @param scheduler queues and cancels the reminder
     * @param prefs the notification switches; Maintenance off means no watching and no reminder
     */
    @Inject
    public MaintenanceReminderWatcher(@NonNull AuthRepository auth, @NonNull UserRepository users,
            @NonNull MaintenanceRepository maintenance, @NonNull MaintenanceReminderScheduler scheduler,
            @NonNull NotificationPrefs prefs) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.users = Objects.requireNonNull(users, "users");
        this.maintenance = Objects.requireNonNull(maintenance, "maintenance");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.prefs = Objects.requireNonNull(prefs, "prefs");
    }

    /** Starts, keeps or stops watching to match who is signed in. Safe to call often. */
    @MainThread
    public void refresh() {
        String uid = auth.currentUid();
        if (uid == null) {
            stopWatching();
            if (!cancelledWhileSignedOut) {
                scheduler.cancel();
                cancelledWhileSignedOut = true;
            }
            return;
        }
        cancelledWhileSignedOut = false;
        if (uid.equals(activeUid)) {
            return;
        }
        if (watching) {
            // Another account signed in on this phone: the earlier owner's reminder must not linger.
            scheduler.cancel();
        }
        stopWatching();
        activeUid = uid;
        profileSource = users.observeProfile(uid);
        profileSource.observeForever(profileObserver);
    }

    /**
     * Call when a notification switch changed: starts watching and queues the reminder when
     * Maintenance is on again, stops and cancels it when it is off.
     */
    @MainThread
    public void onPreferencesChanged() {
        if (activeUid != null) {
            apply();
        }
    }

    /**
     * Tells whether the tasks are being watched.
     *
     * @return true while the signed-in user is the owner and Maintenance notifications are on
     */
    @MainThread
    public boolean isWatching() {
        return watching;
    }

    private void stopWatching() {
        if (profileSource != null) {
            profileSource.removeObserver(profileObserver);
            profileSource = null;
        }
        detachTasks();
        activeUid = null;
        owner = false;
        cancelledForSwitch = false;
    }

    private void detachTasks() {
        if (tasksSource != null) {
            tasksSource.removeObserver(tasksObserver);
            tasksSource = null;
        }
        watching = false;
    }

    private void onProfile(Result<UserProfile> result) {
        if (activeUid == null || !result.isSuccess() || result.getValue() == null) {
            return;
        }
        owner = result.getValue().getRole() == Role.OWNER;
        apply();
    }

    private void apply() {
        boolean want = owner && prefs.isAllowed(NotificationType.MAINTENANCE);
        if (want == watching) {
            if (!want && owner && !cancelledForSwitch) {
                // An owner who switched Maintenance off earlier: the reminder queued back then must go.
                scheduler.cancel();
                cancelledForSwitch = true;
            }
            return;
        }
        if (want) {
            cancelledForSwitch = false;
            watching = true;
            tasksSource = maintenance.observeTasks();
            tasksSource.observeForever(tasksObserver);
        } else {
            detachTasks();
            scheduler.cancel();
            cancelledForSwitch = owner;
        }
    }

    private void onTasks(Result<List<MaintenanceTask>> result) {
        if (result.isSuccess() && result.getValue() != null) {
            scheduler.schedule(result.getValue());
        }
    }
}
