package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeNotificationRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.ZoneOffset;

public class OrderAlertsTest {

    private static final String BUYER = "buyer1";
    private static final String OWNER = "owner1";

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeUserRepository users;
    private FakeNotificationRepository notifications;
    private FakeOrderRepository orders;
    private AlertFixtures.RecordingSink sink;
    private OrderAlerts alerts;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        users = new FakeUserRepository();
        notifications = new FakeNotificationRepository();
        orders = new FakeOrderRepository(Clock.fixed(AlertFixtures.NOW, ZoneOffset.UTC));
        sink = new AlertFixtures.RecordingSink();
        alerts = new OrderAlerts(auth, users, notifications, orders, sink, () -> true,
                new AlertFixtures.PlainTexts());
        users.setProfile(profile(BUYER, Role.BUYER));
        users.setProfile(profile(OWNER, Role.OWNER));
    }

    private static UserProfile profile(String uid, Role role) {
        return UserProfile.builder().uid(uid).role(role).fullName("Test User").email(uid + "@x.com").build();
    }

    private static BuyerNotification unread(String text) {
        return BuyerNotification.forOrder("Title " + text, "Body " + text, "order-" + text, AlertFixtures.NOW);
    }

    @Test
    public void nothingListensWhileSignedOut() {
        alerts.refresh(id -> false);

        assertFalse(alerts.isListening());
    }

    @Test
    public void buyerAlertsForInboxItemsThatArriveAfterSignIn() {
        notifications.add(BUYER, unread("old"));
        auth.setSignedIn(BUYER, "b@x.com");

        alerts.refresh(id -> false);
        assertTrue(alerts.isListening());
        assertTrue("old items are only a baseline", sink.posted.isEmpty());

        notifications.add(BUYER, unread("fresh"));

        assertEquals(1, sink.posted.size());
        assertEquals("order-fresh", sink.posted.get(0).getOrderId());
    }

    @Test
    public void ownerAlertsForNewPendingOrdersOnly() {
        orders.putOrder(AlertFixtures.order("o1", 1, OrderStatus.PENDING));
        auth.setSignedIn(OWNER, "o@x.com");

        alerts.refresh(id -> false);
        assertTrue(sink.posted.isEmpty());

        orders.putOrder(AlertFixtures.order("o2", 2, OrderStatus.PENDING));

        assertEquals(1, sink.posted.size());
        assertEquals("New order WR-0002", sink.posted.get(0).getTitle());
        assertEquals(AlertTarget.OWNER_ORDERS, sink.posted.get(0).getTarget());
    }

    @Test
    public void refreshingAgainKeepsTheSameListeners() {
        auth.setSignedIn(BUYER, "b@x.com");
        alerts.refresh(id -> false);
        notifications.add(BUYER, unread("a"));

        alerts.refresh(id -> false);
        alerts.refresh(id -> false);

        assertEquals(1, sink.posted.size());
    }

    @Test
    public void signOutStopsTheListeners() {
        auth.setSignedIn(BUYER, "b@x.com");
        alerts.refresh(id -> false);

        auth.signOut();
        alerts.refresh(id -> false);
        notifications.add(BUYER, unread("late"));

        assertFalse(alerts.isListening());
        assertTrue(sink.posted.isEmpty());
    }

    @Test
    public void signingInAgainTakesAFreshBaseline() {
        auth.setSignedIn(BUYER, "b@x.com");
        alerts.refresh(id -> false);
        auth.signOut();
        alerts.refresh(id -> false);
        notifications.add(BUYER, unread("while-out"));

        auth.setSignedIn(BUYER, "b@x.com");
        alerts.refresh(id -> false);

        assertTrue(sink.posted.isEmpty());
    }

    @Test
    public void theViewingProbeGivenToRefreshSuppressesTheBuyerAlert() {
        auth.setSignedIn(BUYER, "b@x.com");
        alerts.refresh(id -> id.equals("order-seen"));

        notifications.add(BUYER, unread("seen"));
        notifications.add(BUYER, unread("other"));

        assertEquals(1, sink.posted.size());
        assertEquals("order-other", sink.posted.get(0).getOrderId());
    }
}
