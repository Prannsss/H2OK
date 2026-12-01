package com.h2ok.prannsss.app.work;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeNotificationRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeScheduleRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.StatusNotice;
import com.h2ok.prannsss.app.domain.schedule.OccurrencePlanner;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.function.Predicate;

/**
 * Test helper: the fake repositories wired for a worker run. Time is Monday 2026-11-30 09:00 in
 * Manila (the schedule fixtures' "now"); tomorrow is Tuesday 2026-12-01.
 */
final class WorkFixture {

    static final String OWNER_UID = "owner1";
    static final String BUYER_UID = AppOrderFixtures.BUYER_UID;
    static final String OTHER_BUYER_UID = "buyer2";

    final Clock clock = Clock.fixed(ScheduleFixtures.NOW, ZoneOffset.UTC);
    final FakeAuthRepository auth = new FakeAuthRepository();
    final FakeUserRepository users = new FakeUserRepository();
    final FakeNotificationRepository inbox = new FakeNotificationRepository();
    final FakeScheduleRepository schedules = new FakeScheduleRepository(clock);
    final FakeCatalogRepository catalog = new FakeCatalogRepository();
    final FakeStationRepository station = new FakeStationRepository();
    final FakeCustomerRepository customers = new FakeCustomerRepository();
    final FakeNetworkStatus network = new FakeNetworkStatus();
    final Snapshots snapshots = new Snapshots(Runnable::run, 200L);
    FakeOrderRepository orders = new FakeOrderRepository(clock);

    WorkFixture() {
        users.setProfile(UserProfile.builder().uid(OWNER_UID).role(Role.OWNER).fullName("Owner")
                .email("owner@example.com").onboardingComplete(true).build());
        users.setProfile(AppOrderFixtures.buyer());
        users.setProfile(UserProfile.builder().uid(OTHER_BUYER_UID).role(Role.BUYER).fullName("Pedro Cruz")
                .email("pedro@example.com").onboardingComplete(true).build());
        station.setSettings(AppOrderFixtures.settings());
        catalog.ensureSeeded(r -> { });
        customers.putCustomer(ScheduleFixtures.customer());
        customers.putCustomer(Customer.of(OTHER_BUYER_UID, "Pedro Cruz", null, true, 50_000L, 0L, 0L, 0,
                ScheduleFixtures.NOW));
        schedules.linkNotifications(inbox);
        orders.linkNotifications(inbox);
    }

    /** Replaces the order repository (before {@link #job()}), keeping the inbox link. */
    void useOrders(FakeOrderRepository replacement) {
        orders = replacement;
        orders.linkNotifications(inbox);
    }

    void signInAs(String uid) {
        auth.setSignedIn(uid, uid + "@example.com");
    }

    ScheduleOrderJob job() {
        return new ScheduleOrderJob(auth, users, schedules, orders, catalog, station, customers, network,
                new OccurrencePlanner(ScheduleFixtures.pricer()), ScheduleFixtures.orderBuilder(), snapshots, clock);
    }

    /** An order repository whose scheduled-order creation fails for orders matching the test. */
    static final class FailingOrders extends FakeOrderRepository {

        private final Predicate<Order> failFor;
        private final AppError error;

        FailingOrders(Clock clock, Predicate<Order> failFor, AppError error) {
            super(clock);
            this.failFor = failFor;
            this.error = error;
        }

        @Override
        public void createScheduledOrder(@NonNull Order order, StatusNotice notice,
                @NonNull Callback<Boolean> callback) {
            if (failFor.test(order)) {
                callback.onResult(Result.failure(error));
                return;
            }
            super.createScheduledOrder(order, notice, callback);
        }
    }
}
