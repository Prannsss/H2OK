package com.h2ok.prannsss.app.live;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.domain.live.LiveSummary;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.AlertSink;
import com.h2ok.prannsss.app.notifications.AlertTarget;
import com.h2ok.prannsss.app.notifications.AlertTexts;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;
import com.h2ok.prannsss.app.notifications.FilteringAlertSink;
import com.h2ok.prannsss.app.notifications.NotificationType;
import com.h2ok.prannsss.app.notifications.OrderNotificationIds;
import com.h2ok.prannsss.app.ui.buyer.BuyerFixtures;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * One run of the live service: no alert for what existed at the start, the shared "New order" alert for
 * new PENDING orders with the id the push message uses, the notification switches, and the counts.
 */
public class StationLiveSessionTest {

    private static final Instant AT = Instant.parse("2026-12-08T01:00:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final List<AlertMessage> posted = new ArrayList<>();
    private final AlertSink recording = posted::add;
    private FakeNotificationPrefs prefs;
    private boolean canPost = true;

    @Before
    public void setUp() {
        // Built after the rule: LiveData cannot be set before it runs.
        prefs = new FakeNotificationPrefs();
    }

    private final AlertTexts texts = new AlertTexts() {
        @NonNull
        @Override
        public String newOrderTitle(@NonNull String orderNumber) {
            return "New order " + orderNumber;
        }

        @NonNull
        @Override
        public String fulfilmentLabel(@NonNull Fulfilment fulfilment) {
            return "Delivery";
        }
    };

    private StationLiveSession session() {
        return new StationLiveSession(new FilteringAlertSink(recording, prefs), () -> canPost, texts);
    }

    private static Order order(String id, int sequence, OrderStatus status) {
        return BuyerFixtures.cashOrder(id, sequence, status, AT.plusSeconds(sequence));
    }

    @Test
    public void ordersThatExistedWhenTheServiceStartedDoNotAlert() {
        StationLiveSession session = session();
        List<Order> queue = new ArrayList<>();
        queue.add(order("a", 1, OrderStatus.PENDING));
        queue.add(order("b", 2, OrderStatus.PENDING));

        LiveSummary summary = session.onQueue(queue);

        assertTrue(posted.isEmpty());
        assertEquals(2, summary.getNewOrders());
    }

    @Test
    public void aNewPendingOrderAlertsOnceWithTheSharedNotificationId() {
        StationLiveSession session = session();
        List<Order> queue = new ArrayList<>();
        queue.add(order("a", 1, OrderStatus.PENDING));
        session.onQueue(queue);

        queue.add(order("b", 2, OrderStatus.PENDING));
        session.onQueue(queue);
        session.onQueue(queue);

        assertEquals(1, posted.size());
        AlertMessage alert = posted.get(0);
        assertEquals(AlertTarget.OWNER_ORDERS, alert.getTarget());
        assertEquals("b", alert.getOrderId());
        assertEquals(OrderNotificationIds.forOwnerOrder("b"), alert.getNotificationId());
    }

    @Test
    public void aNewOrderThatIsAlreadyBeyondPendingDoesNotAlert() {
        StationLiveSession session = session();
        List<Order> queue = new ArrayList<>();
        session.onQueue(queue);

        queue.add(order("a", 1, OrderStatus.ACCEPTED));
        session.onQueue(queue);

        assertTrue(posted.isEmpty());
    }

    @Test
    public void theMasterSwitchOffSilencesTheAlertsButNotTheCounts() {
        StationLiveSession session = session();
        List<Order> queue = new ArrayList<>();
        session.onQueue(queue);
        prefs.setMasterEnabled(false);

        queue.add(order("a", 1, OrderStatus.PENDING));
        LiveSummary summary = session.onQueue(queue);

        assertTrue(posted.isEmpty());
        assertEquals(1, summary.getNewOrders());
    }

    @Test
    public void theNewOrdersSwitchOffSilencesTheAlerts() {
        StationLiveSession session = session();
        List<Order> queue = new ArrayList<>();
        session.onQueue(queue);
        prefs.setTypeEnabled(NotificationType.NEW_ORDERS, false);

        queue.add(order("a", 1, OrderStatus.PENDING));
        session.onQueue(queue);

        assertTrue(posted.isEmpty());
    }

    @Test
    public void otherSwitchesDoNotSilenceNewOrders() {
        StationLiveSession session = session();
        List<Order> queue = new ArrayList<>();
        session.onQueue(queue);
        prefs.setTypeEnabled(NotificationType.LOW_STOCK, false);

        queue.add(order("a", 1, OrderStatus.PENDING));
        session.onQueue(queue);

        assertEquals(1, posted.size());
    }

    @Test
    public void withoutThePostingPermissionNothingIsPosted() {
        StationLiveSession session = session();
        List<Order> queue = new ArrayList<>();
        session.onQueue(queue);
        canPost = false;

        queue.add(order("a", 1, OrderStatus.PENDING));
        session.onQueue(queue);

        assertTrue(posted.isEmpty());
    }

    @Test
    public void theCountsFollowTheQueue() {
        StationLiveSession session = session();
        List<Order> queue = new ArrayList<>();
        queue.add(order("a", 1, OrderStatus.PENDING));
        queue.add(order("b", 2, OrderStatus.OUT_FOR_DELIVERY));

        assertEquals(LiveSummary.of(1, 1), session.onQueue(queue));
    }
}
