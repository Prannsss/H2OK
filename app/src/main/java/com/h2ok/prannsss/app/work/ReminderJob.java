package com.h2ok.prannsss.app.work;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.data.repo.ScheduleRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.schedule.Reminder;
import com.h2ok.prannsss.app.domain.schedule.ReminderPlanner;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.notifications.AlertSink;
import com.h2ok.prannsss.app.notifications.NotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationType;
import com.h2ok.prannsss.app.notifications.PostingPermission;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import javax.inject.Inject;

/**
 * The buyer's delivery reminders (spec section 4.5). It works in two steps that share this class:
 * <ul>
 *   <li><b>plan</b> ({@code run(null)}): find the next reminder moment from the buyer's schedules and
 *       orders and queue one run for it, replacing the one that was waiting, or remove the waiting
 *       run when there is nothing to remind (paused schedule, skipped day, nothing upcoming);</li>
 *   <li><b>fire</b> ({@code run(fireAt)}): the queued run has come due. The reminders for that moment
 *       are worked out again from the current data (so a schedule paused in between stays silent),
 *       shown if notifications are allowed, and the next one is planned.</li>
 * </ul>
 * Blocking; call from a background thread. Nothing is planned or shown while Delivery reminders are off (the waiting run is removed). Only the buyer's phone reminds; on an owner's phone or
 * when nobody is signed in the waiting run is removed.
 */
public final class ReminderJob {

    /** What the caller should do after a run. */
    public enum Outcome {
        /** Finished. */
        SUCCESS,
        /** A network problem got in the way; run again later. */
        RETRY
    }

    private final AuthRepository auth;
    private final UserRepository users;
    private final ScheduleRepository schedules;
    private final OrderRepository orders;
    private final CatalogRepository catalog;
    private final StationRepository station;
    private final ReminderPlanner planner;
    private final Snapshots snapshots;
    private final ReminderQueue queue;
    private final ReminderMessages messages;
    private final AlertSink sink;
    private final PostingPermission permission;
    private final Clock clock;
    private final NotificationPrefs prefs;

    /**
     * Creates the job.
     *
     * @param auth tells who is signed in
     * @param users supplies the role
     * @param schedules the buyer's schedules
     * @param orders the buyer's orders
     * @param catalog today's catalog
     * @param station the station settings (reminder time)
     * @param planner works out the reminders
     * @param snapshots reads current values
     * @param queue holds the waiting run
     * @param messages words the reminders
     * @param sink shows the notifications
     * @param permission tells whether showing is allowed
     * @param clock the current time
     * @param prefs the notification switches; Delivery reminders off removes the waiting run
     */
    @Inject
    public ReminderJob(@NonNull AuthRepository auth, @NonNull UserRepository users,
            @NonNull ScheduleRepository schedules, @NonNull OrderRepository orders,
            @NonNull CatalogRepository catalog, @NonNull StationRepository station,
            @NonNull ReminderPlanner planner, @NonNull Snapshots snapshots, @NonNull ReminderQueue queue,
            @NonNull ReminderMessages messages, @NonNull AlertSink sink, @NonNull PostingPermission permission,
            @NonNull Clock clock, @NonNull NotificationPrefs prefs) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.users = Objects.requireNonNull(users, "users");
        this.schedules = Objects.requireNonNull(schedules, "schedules");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.station = Objects.requireNonNull(station, "station");
        this.planner = Objects.requireNonNull(planner, "planner");
        this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
        this.queue = Objects.requireNonNull(queue, "queue");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.sink = Objects.requireNonNull(sink, "sink");
        this.permission = Objects.requireNonNull(permission, "permission");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.prefs = Objects.requireNonNull(prefs, "prefs");
    }

    /**
     * Runs one step.
     *
     * @param fireAt null to plan; the moment the queued run was due to show its reminders
     * @return what to do next
     */
    @NonNull
    public Outcome run(@Nullable Instant fireAt) {
        String uid = auth.currentUid();
        if (uid == null || !prefs.isAllowed(NotificationType.DELIVERY_REMINDERS)) {
            queue.cancelFire();
            return Outcome.SUCCESS;
        }
        Result<UserProfile> profile = snapshots.first(() -> users.observeProfile(uid));
        if (!profile.isSuccess() || profile.getValue() == null) {
            return outcomeOf(profile);
        }
        if (profile.getValue().getRole() != Role.BUYER) {
            queue.cancelFire();
            return Outcome.SUCCESS;
        }
        Result<StationSettings> settings = snapshots.first(station::observeSettings);
        Result<Catalog> goods = snapshots.first(catalog::observeCatalog);
        Result<List<Schedule>> mySchedules = snapshots.first(() -> schedules.observeMySchedules(uid));
        Result<List<Order>> myOrders = snapshots.first(() -> orders.observeMyOrders(uid));
        for (Result<?> loaded : List.of(settings, goods, mySchedules, myOrders)) {
            if (!loaded.isSuccess() || loaded.getValue() == null) {
                return outcomeOf(loaded);
            }
        }
        Data data = new Data(mySchedules.getValue(), myOrders.getValue(), goods.getValue(), settings.getValue());
        Instant now = clock.instant();
        if (fireAt != null) {
            show(fireAt, now, data);
        }
        plan(now, data);
        return Outcome.SUCCESS;
    }

    private void show(Instant fireAt, Instant now, Data data) {
        if (ReminderTiming.isTooLate(fireAt, now) || !permission.canPost()) {
            return;
        }
        List<Reminder> due = data.nextBatch(ReminderTiming.justBefore(fireAt));
        Optional<Instant> first = ReminderTiming.nextFireAt(due);
        if (first.isEmpty() || !first.get().equals(fireAt)) {
            return; // changed since it was queued (paused, skipped, order cancelled): stay silent
        }
        for (Reminder reminder : due) {
            sink.post(messages.messageFor(reminder));
        }
    }

    private void plan(Instant now, Data data) {
        Optional<Instant> next = ReminderTiming.nextFireAt(data.nextBatch(now));
        if (next.isPresent()) {
            queue.scheduleFire(next.get(), now);
        } else {
            queue.cancelFire();
        }
    }

    private static Outcome outcomeOf(Result<?> failure) {
        boolean retry = !failure.isSuccess() && failure.getError().getKind() == AppError.Kind.NETWORK;
        return retry ? Outcome.RETRY : Outcome.SUCCESS;
    }

    /** What the planner needs, loaded once per run. */
    private final class Data {

        private final List<Schedule> schedules;
        private final List<Order> orders;
        private final Catalog catalog;
        private final StationSettings settings;

        Data(List<Schedule> schedules, List<Order> orders, Catalog catalog, StationSettings settings) {
            this.schedules = schedules;
            this.orders = orders;
            this.catalog = catalog;
            this.settings = settings;
        }

        List<Reminder> nextBatch(Instant at) {
            return planner.nextBatch(schedules, orders, catalog, settings, at);
        }
    }
}
