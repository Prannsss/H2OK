package com.h2ok.prannsss.app.work;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.data.repo.ScheduleRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.NotOfferedException;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.order.OrderDraftException;
import com.h2ok.prannsss.app.domain.order.StatusNotice;
import com.h2ok.prannsss.app.domain.schedule.OccurrencePlan;
import com.h2ok.prannsss.app.domain.schedule.OccurrencePlanner;
import com.h2ok.prannsss.app.domain.schedule.OccurrenceSkip;
import com.h2ok.prannsss.app.domain.schedule.OccurrenceToCreate;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleOrderBuilder;
import com.h2ok.prannsss.app.domain.schedule.ScheduledOrderIds;
import com.h2ok.prannsss.app.domain.schedule.ScheduledOrderResult;

import java.time.Clock;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;

/**
 * Creates the scheduled orders that are due (spec section 9.4). It runs on both phones: the owner's
 * phone looks at every active schedule, the buyer's phone only at the buyer's own. Whichever runs
 * first creates the order; the other finds it already there ({@code createScheduledOrder} creates
 * only if absent), so an order exists exactly once. Skipped deliveries are recorded the same way.
 *
 * <p>Blocking: it waits for data and writes, so call {@link #run()} from a background thread. A
 * failure on one item never stops the others. It asks to be retried only for network problems.
 */
public final class ScheduleOrderJob {

    /** What the caller should do after a run. */
    public enum Outcome {
        /** Finished (also when there was nothing to do or the problem will not go away by itself). */
        SUCCESS,
        /** A network problem got in the way; run again later. */
        RETRY
    }

    /** What one run did. Immutable. */
    public static final class Report {

        private final Outcome outcome;
        private final int created;
        private final int alreadyExisting;
        private final int skipsRecorded;
        private final int failed;

        Report(Outcome outcome, int created, int alreadyExisting, int skipsRecorded, int failed) {
            this.outcome = outcome;
            this.created = created;
            this.alreadyExisting = alreadyExisting;
            this.skipsRecorded = skipsRecorded;
            this.failed = failed;
        }

        /**
         * Returns what to do next.
         *
         * @return the outcome
         */
        @NonNull
        public Outcome getOutcome() {
            return outcome;
        }

        /**
         * Returns how many orders this run created.
         *
         * @return zero or more
         */
        public int getCreated() {
            return created;
        }

        /**
         * Returns how many orders the other phone had already created.
         *
         * @return zero or more
         */
        public int getAlreadyExisting() {
            return alreadyExisting;
        }

        /**
         * Returns how many skip notes this run wrote.
         *
         * @return zero or more
         */
        public int getSkipsRecorded() {
            return skipsRecorded;
        }

        /**
         * Returns how many items failed.
         *
         * @return zero or more
         */
        public int getFailed() {
            return failed;
        }

        @NonNull
        @Override
        public String toString() {
            return "Report{" + outcome + ", created=" + created + ", existing=" + alreadyExisting
                    + ", skips=" + skipsRecorded + ", failed=" + failed + '}';
        }
    }

    private final AuthRepository auth;
    private final UserRepository users;
    private final ScheduleRepository schedules;
    private final OrderRepository orders;
    private final CatalogRepository catalog;
    private final StationRepository station;
    private final CustomerRepository customers;
    private final NetworkStatus network;
    private final OccurrencePlanner planner;
    private final ScheduleOrderBuilder builder;
    private final Snapshots snapshots;
    private final Clock clock;

    /**
     * Creates the job.
     *
     * @param auth tells who is signed in
     * @param users supplies the role
     * @param schedules the schedules and the skip notes
     * @param orders the existing orders and the creation of new ones
     * @param catalog today's catalog
     * @param station the station settings
     * @param customers the customer records
     * @param network tells whether the phone is online
     * @param planner decides what to create
     * @param builder builds the orders
     * @param snapshots reads current values
     * @param clock the current time
     */
    @Inject
    public ScheduleOrderJob(@NonNull AuthRepository auth, @NonNull UserRepository users,
            @NonNull ScheduleRepository schedules, @NonNull OrderRepository orders,
            @NonNull CatalogRepository catalog, @NonNull StationRepository station,
            @NonNull CustomerRepository customers, @NonNull NetworkStatus network,
            @NonNull OccurrencePlanner planner, @NonNull ScheduleOrderBuilder builder,
            @NonNull Snapshots snapshots, @NonNull Clock clock) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.users = Objects.requireNonNull(users, "users");
        this.schedules = Objects.requireNonNull(schedules, "schedules");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.station = Objects.requireNonNull(station, "station");
        this.customers = Objects.requireNonNull(customers, "customers");
        this.network = Objects.requireNonNull(network, "network");
        this.planner = Objects.requireNonNull(planner, "planner");
        this.builder = Objects.requireNonNull(builder, "builder");
        this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Runs the job once for whoever is signed in.
     *
     * @return what happened; never null
     */
    @NonNull
    public Report run() {
        if (!network.isOnline()) {
            return new Report(Outcome.RETRY, 0, 0, 0, 0);
        }
        String uid = auth.currentUid();
        if (uid == null) {
            return new Report(Outcome.SUCCESS, 0, 0, 0, 0);
        }
        Result<UserProfile> profile = snapshots.first(() -> users.observeProfile(uid));
        if (!profile.isSuccess() || profile.getValue() == null) {
            return unloaded(profile);
        }
        Role role = profile.getValue().getRole();
        Result<StationSettings> settings = snapshots.first(station::observeSettings);
        if (!settings.isSuccess() || settings.getValue() == null) {
            return unloaded(settings);
        }
        Result<Catalog> goods = snapshots.first(catalog::observeCatalog);
        if (!goods.isSuccess() || goods.getValue() == null) {
            return unloaded(goods);
        }
        boolean owner = role == Role.OWNER;
        Result<List<Schedule>> scheduleResult = snapshots.first(
                () -> owner ? schedules.observeAllActive() : schedules.observeMySchedules(uid));
        if (!scheduleResult.isSuccess() || scheduleResult.getValue() == null) {
            return unloaded(scheduleResult);
        }
        Result<List<Order>> orderResult = snapshots.first(
                () -> owner ? orders.observeQueue() : orders.observeMyOrders(uid));
        if (!orderResult.isSuccess() || orderResult.getValue() == null) {
            return unloaded(orderResult);
        }
        List<Schedule> mine = scheduleResult.getValue();
        Result<Map<String, Customer>> customerResult = owner ? allCustomers() : customersOf(mine);
        if (!customerResult.isSuccess() || customerResult.getValue() == null) {
            return unloaded(customerResult);
        }
        OccurrencePlan plan = planner.plan(mine, clock.instant(), settings.getValue(), goods.getValue(),
                customerResult.getValue(), ScheduledOrderIds.of(orderResult.getValue()));
        return execute(plan, goods.getValue(), settings.getValue(), customerResult.getValue());
    }

    private Report execute(OccurrencePlan plan, Catalog goods, StationSettings settings,
            Map<String, Customer> customerById) {
        int created = 0;
        int existing = 0;
        int skips = 0;
        int failed = 0;
        boolean retry = false;
        for (OccurrenceToCreate occurrence : plan.getToCreate()) {
            ScheduledOrderResult built;
            try {
                built = builder.build(occurrence, goods, settings,
                        customerById.get(occurrence.getSchedule().getCustomerId()));
            } catch (NotOfferedException | OrderDraftException | IllegalArgumentException e) {
                failed++;
                continue;
            }
            Result<Boolean> saved = CallbackAwait.result(
                    cb -> orders.createScheduledOrder(built.getOrder(), built.getNotice(), cb));
            if (!saved.isSuccess()) {
                failed++;
                retry |= isRetryable(saved.getError());
            } else if (Boolean.TRUE.equals(saved.getValue())) {
                created++;
            } else {
                existing++;
            }
        }
        for (OccurrenceSkip skip : plan.getSkips()) {
            Result<Boolean> saved = CallbackAwait.result(
                    cb -> schedules.recordSkip(skip, StatusNotice.skipped(skip), cb));
            if (!saved.isSuccess()) {
                failed++;
                retry |= isRetryable(saved.getError());
            } else if (Boolean.TRUE.equals(saved.getValue())) {
                skips++;
            }
        }
        return new Report(retry ? Outcome.RETRY : Outcome.SUCCESS, created, existing, skips, failed);
    }

    private Result<Map<String, Customer>> allCustomers() {
        Result<List<Customer>> all = snapshots.first(customers::observeCustomers);
        if (!all.isSuccess() || all.getValue() == null) {
            return Result.failure(all.isSuccess()
                    ? AppError.of(AppError.Kind.NOT_FOUND, "No customers") : all.getError());
        }
        Map<String, Customer> byId = new HashMap<>();
        for (Customer customer : all.getValue()) {
            byId.put(customer.getId(), customer);
        }
        return Result.success(byId);
    }

    private Result<Map<String, Customer>> customersOf(List<Schedule> mine) {
        Set<String> ids = new LinkedHashSet<>();
        for (Schedule schedule : mine) {
            ids.add(schedule.getCustomerId());
        }
        Map<String, Customer> byId = new HashMap<>();
        for (String id : ids) {
            Result<Customer> one = snapshots.first(() -> customers.observeCustomer(id));
            if (one.isSuccess() && one.getValue() != null) {
                byId.put(id, one.getValue());
            } else if (!one.isSuccess() && one.getError().getKind() != AppError.Kind.NOT_FOUND) {
                return Result.failure(one.getError());
            }
            // A missing record stays out of the map: the planner turns that into a skip note.
        }
        return Result.success(byId);
    }

    private static Report unloaded(Result<?> failure) {
        boolean retry = !failure.isSuccess() && isRetryable(failure.getError());
        return new Report(retry ? Outcome.RETRY : Outcome.SUCCESS, 0, 0, 0, 1);
    }

    private static boolean isRetryable(AppError error) {
        return error.getKind() == AppError.Kind.NETWORK;
    }
}
