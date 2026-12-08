package com.h2ok.prannsss.app.notifications.push;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeNotificationRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.notifications.AlertTexts;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;
import com.h2ok.prannsss.app.notifications.OrderAlerts;
import com.h2ok.prannsss.app.ui.buyer.BuyerFixtures;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.ZoneOffset;

/** The buyer's live order list drives the tracker, and the tracker and the in-app alert do not duplicate. */
public class OrderAlertsTrackerTest {

    private static final String BUYER = "buyer1";

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeNotificationRepository notifications;
    private FakeOrderRepository orders;
    private PushFakes.RecordingTrackerSink trackerSink;
    private PushFakes.RecordingAlerts alerts;
    private OrderAlerts orderAlerts;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        FakeUserRepository users = new FakeUserRepository();
        notifications = new FakeNotificationRepository();
        orders = new FakeOrderRepository(Clock.fixed(AppOrderFixtures.NOW, ZoneOffset.UTC));
        trackerSink = new PushFakes.RecordingTrackerSink();
        alerts = new PushFakes.RecordingAlerts();
        FakeNotificationPrefs prefs = new FakeNotificationPrefs();
        BuyerOrderTracker tracker = new BuyerOrderTracker(trackerSink, alerts, prefs, () -> true,
                new PushFakes.PlainTexts());
        orderAlerts = new OrderAlerts(auth, users, notifications, orders, alerts, () -> true, new Texts(), tracker);
        users.setProfile(UserProfile.builder().uid(BUYER).role(Role.BUYER).fullName("Test").email("b@x.com")
                .build());
    }

    private Order order(OrderStatus status) {
        return BuyerFixtures.cashOrder("o1", 1, status, AppOrderFixtures.NOW).toBuilder().buyerUid(BUYER).build();
    }

    @Test
    public void aStatusChangeWhileTheAppIsOpenUpdatesTheTracker() {
        orders.putOrder(order(OrderStatus.ACCEPTED));
        auth.setSignedIn(BUYER, "b@x.com");
        orderAlerts.refresh(id -> false);
        assertTrue(trackerSink.events.isEmpty());

        orders.putOrder(order(OrderStatus.OUT_FOR_DELIVERY));

        assertEquals("show:o1", trackerSink.events.get(0));
        assertEquals(3, (int) trackerSink.steps.get(0));
    }

    @Test
    public void theInboxAlertIsSkippedForAnOrderTheTrackerShows() {
        orders.putOrder(order(OrderStatus.ACCEPTED));
        auth.setSignedIn(BUYER, "b@x.com");
        orderAlerts.refresh(id -> false);
        orders.putOrder(order(OrderStatus.PREPARING));

        notifications.add(BUYER, BuyerNotification.forOrder("Preparing", "Filling", "o1", AppOrderFixtures.NOW));

        assertTrue(alerts.posted.isEmpty());
    }

    @Test
    public void signOutForgetsTheTracker() {
        orders.putOrder(order(OrderStatus.ACCEPTED));
        auth.setSignedIn(BUYER, "b@x.com");
        orderAlerts.refresh(id -> false);
        orders.putOrder(order(OrderStatus.PREPARING));

        auth.signOut();
        orderAlerts.refresh(id -> false);
        orders.putOrder(order(OrderStatus.OUT_FOR_DELIVERY));

        assertEquals(1, trackerSink.events.size());
    }

    private static final class Texts implements AlertTexts {
        @Override
        public String newOrderTitle(String orderNumber) {
            return "New " + orderNumber;
        }

        @Override
        public String fulfilmentLabel(com.h2ok.prannsss.app.domain.model.Fulfilment fulfilment) {
            return "x";
        }
    }
}
