package com.h2ok.prannsss.app.notifications.push;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationType;
import com.h2ok.prannsss.app.ui.buyer.BuyerFixtures;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Instant;
import java.util.List;

public class BuyerOrderTrackerTest {

    private static final Instant NOW = Instant.parse("2026-12-02T01:00:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeNotificationPrefs prefs;
    private PushFakes.RecordingTrackerSink sink;
    private PushFakes.RecordingAlerts alerts;
    private boolean canPost;
    private BuyerOrderTracker tracker;

    @Before
    public void setUp() {
        prefs = new FakeNotificationPrefs();
        sink = new PushFakes.RecordingTrackerSink();
        alerts = new PushFakes.RecordingAlerts();
        canPost = true;
        tracker = new BuyerOrderTracker(sink, alerts, prefs, () -> canPost, new PushFakes.PlainTexts());
    }

    private static Order order(String id, int sequence, OrderStatus status) {
        return BuyerFixtures.cashOrder(id, sequence, status, NOW);
    }

    @Test
    public void theFirstListIsOnlyABaseline() {
        tracker.onBuyerOrders(List.of(order("o1", 1, OrderStatus.PREPARING)));

        assertTrue(sink.events.isEmpty());
    }

    @Test
    public void aLaterStatusChangeUpdatesTheTracker() {
        tracker.onBuyerOrders(List.of(order("o1", 1, OrderStatus.ACCEPTED)));

        tracker.onBuyerOrders(List.of(order("o1", 1, OrderStatus.PREPARING)));

        assertEquals(List.of("show:o1"), sink.events);
        assertEquals("PREPARING - WR-0001", sink.titles.get(0));
        assertEquals(2, (int) sink.steps.get(0));
    }

    @Test
    public void anUnchangedListDoesNothing() {
        List<Order> list = List.of(order("o1", 1, OrderStatus.ACCEPTED));
        tracker.onBuyerOrders(list);

        tracker.onBuyerOrders(list);

        assertTrue(sink.events.isEmpty());
    }

    @Test
    public void aNewOrderAfterTheBaselineIsTrackedFromItsFirstStatus() {
        tracker.onBuyerOrders(List.of());

        tracker.onBuyerOrders(List.of(order("o2", 2, OrderStatus.ACCEPTED)));

        assertEquals(List.of("show:o2"), sink.events);
    }

    @Test
    public void thePushAndTheInAppListShareOneNotificationId() {
        tracker.onStatus("o1", "WR-0001", OrderStatus.PREPARING, null, null);
        tracker.onBuyerOrders(List.of(order("o1", 1, OrderStatus.ACCEPTED)));
        tracker.onBuyerOrders(List.of(order("o1", 1, OrderStatus.OUT_FOR_DELIVERY)));

        assertEquals(List.of("show:o1", "show:o1"), sink.events);
        assertEquals(BuyerOrderTracker.notificationId("o1"), BuyerOrderTracker.notificationId("o1"));
        assertNotEquals(BuyerOrderTracker.notificationId("o1"), BuyerOrderTracker.notificationId("o2"));
    }

    @Test
    public void isTrackingAfterAStepAndNotAfterTheOrderEnds() {
        assertFalse(tracker.isTracking("o1"));

        tracker.onStatus("o1", null, OrderStatus.ACCEPTED, null, null);
        assertTrue(tracker.isTracking("o1"));

        tracker.onStatus("o1", null, OrderStatus.DECLINED, null, null);
        assertFalse(tracker.isTracking("o1"));
    }

    @Test
    public void anEndedOrderInTheAppSwapsTheTrackerForANormalNotification() {
        tracker.onBuyerOrders(List.of(order("o1", 1, OrderStatus.PREPARING)));

        tracker.onBuyerOrders(List.of(order("o1", 1, OrderStatus.DECLINED)));

        assertEquals(List.of("cancel:o1"), sink.events);
        assertEquals(1, alerts.posted.size());
        assertEquals(BuyerOrderTracker.notificationId("o1"), alerts.posted.get(0).getNotificationId());
    }

    @Test
    public void turningOrderUpdatesOffRemovesAShowingTracker() {
        tracker.onStatus("o1", null, OrderStatus.PREPARING, null, null);
        prefs.setTypeEnabled(NotificationType.ORDER_UPDATES, false);

        tracker.onStatus("o1", null, OrderStatus.OUT_FOR_DELIVERY, null, null);

        assertEquals(List.of("show:o1", "cancel:o1"), sink.events);
        assertFalse(tracker.isTracking("o1"));
    }

    @Test
    public void withoutPermissionNothingIsShown() {
        canPost = false;

        tracker.onStatus("o1", null, OrderStatus.PREPARING, null, null);
        tracker.onStatus("o1", null, OrderStatus.DECLINED, null, null);

        assertTrue(sink.events.stream().noneMatch(e -> e.startsWith("show")));
        assertTrue(alerts.posted.isEmpty());
    }

    @Test
    public void resetForgetsEverything() {
        tracker.onBuyerOrders(List.of(order("o1", 1, OrderStatus.ACCEPTED)));
        tracker.onStatus("o1", null, OrderStatus.ACCEPTED, null, null);

        tracker.reset();
        tracker.onBuyerOrders(List.of(order("o1", 1, OrderStatus.PREPARING)));

        assertFalse(tracker.isTracking("o1"));
        assertEquals(List.of("show:o1"), sink.events);
    }
}
