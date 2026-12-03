package com.h2ok.prannsss.app.work;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.MaintenanceRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceReminderPlanner;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.report.ReportRange;
import com.h2ok.prannsss.app.notifications.MaintenanceReminderAlerter;
import com.h2ok.prannsss.app.notifications.NotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationType;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * The owner's maintenance reminder for when the app is closed: reads the tasks once, posts one
 * notification for the tasks due today or overdue, then queues the next reminder. Does nothing for a
 * buyer or when nobody is signed in. Blocking, so call {@link #run()} from a background thread.
 */
public final class MaintenanceReminderJob {

    /** What the caller should do after a run. */
    public enum Outcome {
        /** Finished, also when there was nothing to do. */
        SUCCESS,
        /** The data could not be read in time; run again later. */
        RETRY
    }

    private final AuthRepository auth;
    private final UserRepository users;
    private final MaintenanceRepository maintenance;
    private final Snapshots snapshots;
    private final MaintenanceReminderAlerter alerter;
    private final MaintenanceReminderScheduler scheduler;
    private final Clock clock;
    private final NotificationPrefs prefs;

    /**
     * Creates the job.
     *
     * @param auth tells who is signed in
     * @param users supplies the role
     * @param maintenance the maintenance tasks
     * @param snapshots reads current values
     * @param alerter posts the notification
     * @param scheduler queues the next reminder
     * @param clock tells the current time
     * @param prefs the notification switches; Maintenance off means no reminder and none queued
     */
    @Inject
    public MaintenanceReminderJob(@NonNull AuthRepository auth, @NonNull UserRepository users,
            @NonNull MaintenanceRepository maintenance, @NonNull Snapshots snapshots,
            @NonNull MaintenanceReminderAlerter alerter, @NonNull MaintenanceReminderScheduler scheduler,
            @NonNull Clock clock, @NonNull NotificationPrefs prefs) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.users = Objects.requireNonNull(users, "users");
        this.maintenance = Objects.requireNonNull(maintenance, "maintenance");
        this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
        this.alerter = Objects.requireNonNull(alerter, "alerter");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.prefs = Objects.requireNonNull(prefs, "prefs");
    }

    /**
     * Runs the reminder once.
     *
     * @return what to do next; never null
     */
    @NonNull
    public Outcome run() {
        String uid = auth.currentUid();
        if (uid == null || !prefs.isAllowed(NotificationType.MAINTENANCE)) {
            scheduler.cancel();
            return Outcome.SUCCESS;
        }
        Result<UserProfile> profile = snapshots.first(() -> users.observeProfile(uid));
        if (!profile.isSuccess() || profile.getValue() == null) {
            return Outcome.RETRY;
        }
        if (profile.getValue().getRole() != Role.OWNER) {
            scheduler.cancel();
            return Outcome.SUCCESS;
        }
        Result<List<MaintenanceTask>> tasks = snapshots.first(maintenance::observeTasks);
        if (!tasks.isSuccess() || tasks.getValue() == null) {
            return Outcome.RETRY;
        }
        alerter.announce(dueOn(tasks.getValue(), today()));
        scheduler.schedule(tasks.getValue());
        return Outcome.SUCCESS;
    }

    /** Queues a run at the next 8 AM, for when this run could not read the data and gives up. */
    public void scheduleTomorrow() {
        Instant next = today().plusDays(1).atTime(MaintenanceReminderPlanner.DEFAULT_TIME)
                .atZone(ReportRange.ZONE).toInstant();
        scheduler.scheduleAt(next);
    }

    private LocalDate today() {
        return clock.instant().atZone(ReportRange.ZONE).toLocalDate();
    }

    private static List<MaintenanceTask> dueOn(List<MaintenanceTask> tasks, LocalDate today) {
        List<MaintenanceTask> due = new ArrayList<>();
        for (MaintenanceTask task : tasks) {
            if (!task.getNextDue().isAfter(today)) {
                due.add(task);
            }
        }
        due.sort(Comparator.comparing(MaintenanceTask::getNextDue).thenComparing(MaintenanceTask::getName)
                .thenComparing(MaintenanceTask::getId));
        return due;
    }
}
