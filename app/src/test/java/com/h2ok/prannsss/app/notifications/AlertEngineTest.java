package com.h2ok.prannsss.app.notifications;

import static com.h2ok.prannsss.app.notifications.AlertFixtures.note;
import static com.h2ok.prannsss.app.notifications.AlertFixtures.order;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.OrderStatus;

import org.junit.Before;
import org.junit.Test;

import java.util.List;

public class AlertEngineTest {

    private AlertFixtures.RecordingSink sink;
    private boolean canPost;
    private String viewedOrder;
    private AlertEngine engine;

    @Before
    public void setUp() {
        sink = new AlertFixtures.RecordingSink();
        canPost = true;
        viewedOrder = null;
        engine = new AlertEngine(sink, () -> canPost, new AlertFixtures.PlainTexts(),
                id -> id.equals(viewedOrder));
    }

    @Test
    public void firstBuyerInboxIsOnlyABaseline() {
        engine.onBuyerInbox(List.of(note("a", false, 5), note("b", false, 9)));

        assertTrue(sink.posted.isEmpty());
    }

    @Test
    public void newUnreadBuyerItemAlertsOnceWithStoredText() {
        engine.onBuyerInbox(List.of(note("a", false, 5)));
        engine.onBuyerInbox(List.of(note("n", false, 0), note("a", false, 5)));
        engine.onBuyerInbox(List.of(note("n", false, 0), note("a", false, 5)));

        assertEquals(1, sink.posted.size());
        AlertMessage message = sink.posted.get(0);
        assertEquals("Title n", message.getTitle());
        assertEquals("Body n", message.getBody());
        assertEquals("order-n", message.getOrderId());
        assertEquals(AlertTarget.BUYER_TRACKING, message.getTarget());
        assertEquals(NotificationChannelId.ORDERS, message.getChannel());
    }

    @Test
    public void newItemThatIsAlreadyReadDoesNotAlert() {
        engine.onBuyerInbox(List.of());
        engine.onBuyerInbox(List.of(note("r", true, 1)));

        assertTrue(sink.posted.isEmpty());
    }

    @Test
    public void anItemThatWasSeenNeverAlertsAgain() {
        engine.onBuyerInbox(List.of(note("a", false, 5)));
        engine.onBuyerInbox(List.of(note("a", true, 5)));
        engine.onBuyerInbox(List.of(note("a", false, 5)));

        assertTrue(sink.posted.isEmpty());
    }

    @Test
    public void severalNewItemsPostOldestFirst() {
        engine.onBuyerInbox(List.of());
        engine.onBuyerInbox(List.of(note("new", false, 1), note("old", false, 8)));

        assertEquals("Title old", sink.posted.get(0).getTitle());
        assertEquals("Title new", sink.posted.get(1).getTitle());
    }

    @Test
    public void withoutPermissionNothingIsPostedAndItemsStaySeen() {
        engine.onBuyerInbox(List.of());
        canPost = false;
        engine.onBuyerInbox(List.of(note("a", false, 0)));
        canPost = true;
        engine.onBuyerInbox(List.of(note("a", false, 0)));

        assertTrue(sink.posted.isEmpty());
    }

    @Test
    public void buyerAlertIsSkippedOnTheOrderScreenThatIsInFront() {
        engine.onBuyerInbox(List.of());
        viewedOrder = "order-a";
        engine.onBuyerInbox(List.of(note("a", false, 0), note("b", false, 0)));

        assertEquals(1, sink.posted.size());
        assertEquals("order-b", sink.posted.get(0).getOrderId());
    }

    @Test
    public void firstOwnerQueueIsOnlyABaseline() {
        engine.onOwnerQueue(List.of(order("o1", 1, OrderStatus.PENDING)));

        assertTrue(sink.posted.isEmpty());
    }

    @Test
    public void newPendingOrderAlertsWithNumberItemsAndSlot() {
        engine.onOwnerQueue(List.of(order("o1", 1, OrderStatus.ACCEPTED)));
        engine.onOwnerQueue(List.of(order("o43", 43, OrderStatus.PENDING), order("o1", 1, OrderStatus.ACCEPTED)));

        assertEquals(1, sink.posted.size());
        AlertMessage message = sink.posted.get(0);
        assertEquals("New order WR-0043", message.getTitle());
        assertTrue(message.getBody(), message.getBody().startsWith("3× "));
        assertTrue(message.getBody(), message.getBody().contains(" · Delivery 10–12"));
        assertEquals(AlertTarget.OWNER_ORDERS, message.getTarget());
        assertEquals("o43", message.getOrderId());
    }

    @Test
    public void newOrderThatIsNotPendingDoesNotAlert() {
        engine.onOwnerQueue(List.of());
        engine.onOwnerQueue(List.of(order("o2", 2, OrderStatus.COMPLETED)));

        assertTrue(sink.posted.isEmpty());
    }

    @Test
    public void ownerOrderAlertsOnlyOnceEvenWhenItsStatusChangesAndComesBack() {
        engine.onOwnerQueue(List.of());
        engine.onOwnerQueue(List.of(order("o3", 3, OrderStatus.PENDING)));
        engine.onOwnerQueue(List.of(order("o3", 3, OrderStatus.ACCEPTED)));
        engine.onOwnerQueue(List.of(order("o3", 3, OrderStatus.PENDING)));

        assertEquals(1, sink.posted.size());
    }

    @Test
    public void ownerAlertNeedsPermissionButIgnoresTheOrderScreen() {
        engine.onOwnerQueue(List.of());
        canPost = false;
        engine.onOwnerQueue(List.of(order("o4", 4, OrderStatus.PENDING)));
        canPost = true;
        viewedOrder = "o5";
        engine.onOwnerQueue(List.of(order("o4", 4, OrderStatus.PENDING), order("o5", 5, OrderStatus.PENDING)));

        assertEquals(1, sink.posted.size());
        assertEquals("o5", sink.posted.get(0).getOrderId());
    }

    @Test
    public void resetTakesANewBaseline() {
        engine.onBuyerInbox(List.of());
        engine.reset();
        engine.onBuyerInbox(List.of(note("a", false, 0)));

        assertTrue(sink.posted.isEmpty());
    }

    @Test
    public void notificationIdsAreStablePerItem() {
        engine.onBuyerInbox(List.of());
        engine.onBuyerInbox(List.of(note("a", false, 0)));
        AlertEngine second = new AlertEngine(sink, () -> true, new AlertFixtures.PlainTexts(), id -> false);
        second.onBuyerInbox(List.of());
        second.onBuyerInbox(List.of(note("a", false, 0)));

        assertEquals(sink.posted.get(0).getNotificationId(), sink.posted.get(1).getNotificationId());
    }
}
