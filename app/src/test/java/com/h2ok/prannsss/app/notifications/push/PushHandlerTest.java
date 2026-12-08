package com.h2ok.prannsss.app.notifications.push;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.AlertTarget;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;
import com.h2ok.prannsss.app.notifications.FilteringAlertSink;
import com.h2ok.prannsss.app.notifications.NotificationChannelId;
import com.h2ok.prannsss.app.notifications.NotificationType;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class PushHandlerTest {

    private static final String UID = "uid-1";

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private PushFakes.MemoryStore store;
    private FakeNotificationPrefs prefs;
    private PushFakes.RecordingAlerts alerts;
    private PushFakes.RecordingTrackerSink trackerSink;
    private boolean canPost;
    private PushHandler handler;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        store = new PushFakes.MemoryStore();
        prefs = new FakeNotificationPrefs();
        alerts = new PushFakes.RecordingAlerts();
        trackerSink = new PushFakes.RecordingTrackerSink();
        canPost = true;
        PushFakes.PlainTexts texts = new PushFakes.PlainTexts();
        BuyerOrderTracker tracker = new BuyerOrderTracker(trackerSink, new FilteringAlertSink(alerts, prefs),
                prefs, () -> canPost, texts);
        handler = new PushHandler(auth, store, prefs, new FilteringAlertSink(alerts, prefs), () -> canPost, texts,
                tracker);
    }

    private void signIn(Role role) {
        auth.setSignedIn(UID, "a@b.c");
        store.saveRole(UID, role);
    }

    private static Map<String, String> data(String kind, String status) {
        Map<String, String> map = new HashMap<>();
        map.put("kind", kind);
        map.put("orderId", "o1");
        map.put("orderNumber", "WR-0142");
        map.put("title", "Pushed title");
        map.put("body", "Pushed body");
        if (status != null) {
            map.put("status", status);
        }
        return map;
    }

    @Test
    public void newOrderPostsOneOwnerNotificationOnTheOrdersChannel() {
        signIn(Role.OWNER);

        handler.handle(data("NEW_ORDER", null));

        assertEquals(1, alerts.posted.size());
        AlertMessage posted = alerts.posted.get(0);
        assertEquals(NotificationChannelId.ORDERS, posted.getChannel());
        assertEquals(AlertTarget.OWNER_ORDERS, posted.getTarget());
        assertEquals("Pushed title", posted.getTitle());
        assertEquals("Pushed body", posted.getBody());
        assertEquals("o1", posted.getOrderId());
    }

    @Test
    public void newOrderUsesTheSameIdAsTheInAppAlertAndAsTheCancelledPush() {
        signIn(Role.OWNER);

        handler.handle(data("NEW_ORDER", null));
        handler.handle(data("ORDER_CANCELLED", null));

        assertEquals(alerts.posted.get(0).getNotificationId(), alerts.posted.get(1).getNotificationId());
        assertEquals(("order:o1").hashCode(), alerts.posted.get(0).getNotificationId());
    }

    @Test
    public void missingTitleAndBodyFallBackToTheAppsOwnWords() {
        signIn(Role.OWNER);
        Map<String, String> map = data("NEW_ORDER", null);
        map.remove("title");
        map.remove("body");

        handler.handle(map);

        assertEquals("fallback NEW_ORDER WR-0142", alerts.posted.get(0).getTitle());
        assertEquals("fallback body NEW_ORDER", alerts.posted.get(0).getBody());
    }

    @Test
    public void ownerKindsNeedTheNewOrdersSwitch() {
        signIn(Role.OWNER);
        prefs.setTypeEnabled(NotificationType.NEW_ORDERS, false);

        handler.handle(data("NEW_ORDER", null));
        handler.handle(data("ORDER_CANCELLED", null));

        assertTrue(alerts.posted.isEmpty());
    }

    @Test
    public void ownerKindsNeedTheMasterSwitch() {
        signIn(Role.OWNER);
        prefs.setMasterEnabled(false);

        handler.handle(data("NEW_ORDER", null));

        assertTrue(alerts.posted.isEmpty());
    }

    @Test
    public void otherSwitchesDoNotBlockOwnerOrders() {
        signIn(Role.OWNER);
        prefs.setTypeEnabled(NotificationType.ORDER_UPDATES, false);
        prefs.setTypeEnabled(NotificationType.LOW_STOCK, false);

        handler.handle(data("NEW_ORDER", null));

        assertEquals(1, alerts.posted.size());
    }

    @Test
    public void nothingIsPostedWithoutPermission() {
        signIn(Role.OWNER);
        canPost = false;

        handler.handle(data("NEW_ORDER", null));

        assertTrue(alerts.posted.isEmpty());
    }

    @Test
    public void buyerStatusShowsTheTracker() {
        signIn(Role.BUYER);

        handler.handle(data("ORDER_STATUS", "OUT_FOR_DELIVERY"));

        assertEquals(1, trackerSink.events.size());
        assertEquals("show:o1", trackerSink.events.get(0));
        assertEquals("OUT_FOR_DELIVERY - WR-0142", trackerSink.titles.get(0));
        assertEquals(3, (int) trackerSink.steps.get(0));
        assertTrue(alerts.posted.isEmpty());
    }

    @Test
    public void buyerStatusNeedsTheOrderUpdatesSwitch() {
        signIn(Role.BUYER);
        prefs.setTypeEnabled(NotificationType.ORDER_UPDATES, false);

        handler.handle(data("ORDER_STATUS", "PREPARING"));

        assertTrue(alerts.posted.isEmpty());
        assertTrue(trackerSink.events.stream().noneMatch(e -> e.startsWith("show")));
    }

    @Test
    public void buyerStatusNeedsTheMasterSwitch() {
        signIn(Role.BUYER);
        prefs.setMasterEnabled(false);

        handler.handle(data("ORDER_STATUS", "PREPARING"));

        assertTrue(trackerSink.events.stream().noneMatch(e -> e.startsWith("show")));
    }

    @Test
    public void buyerStatusIgnoresTheNewOrdersSwitch() {
        signIn(Role.BUYER);
        prefs.setTypeEnabled(NotificationType.NEW_ORDERS, false);

        handler.handle(data("ORDER_STATUS", "ACCEPTED"));

        assertEquals(1, trackerSink.events.size());
    }

    @Test
    public void aDeclinedOrderCancelsTheTrackerAndPostsANormalNotification() {
        signIn(Role.BUYER);
        handler.handle(data("ORDER_STATUS", "PREPARING"));

        handler.handle(data("ORDER_STATUS", "DECLINED"));

        assertEquals("cancel:o1", trackerSink.events.get(trackerSink.events.size() - 1));
        assertEquals(1, alerts.posted.size());
        assertEquals("Pushed title", alerts.posted.get(0).getTitle());
        assertEquals(AlertTarget.BUYER_TRACKING, alerts.posted.get(0).getTarget());
        assertEquals(BuyerOrderTracker.notificationId("o1"), alerts.posted.get(0).getNotificationId());
    }

    @Test
    public void aCancelledAndAVoidedOrderAlsoEndTheTracker() {
        signIn(Role.BUYER);

        handler.handle(data("ORDER_STATUS", "CANCELLED"));
        handler.handle(data("ORDER_STATUS", "VOIDED"));

        assertEquals(2, alerts.posted.size());
    }

    @Test
    public void completedShowsTheFinalState() {
        signIn(Role.BUYER);

        handler.handle(data("ORDER_STATUS", "COMPLETED"));

        assertEquals("DELIVERED - WR-0142", trackerSink.titles.get(0));
        assertEquals(4, (int) trackerSink.steps.get(0));
        assertTrue(trackerSink.finishedFlags.get(0));
    }

    @Test
    public void aPendingStatusShowsNothing() {
        signIn(Role.BUYER);

        handler.handle(data("ORDER_STATUS", "PENDING"));

        assertTrue(trackerSink.events.isEmpty());
        assertTrue(alerts.posted.isEmpty());
    }

    @Test
    public void ownerKindsAreIgnoredForABuyer() {
        signIn(Role.BUYER);

        handler.handle(data("NEW_ORDER", null));
        handler.handle(data("ORDER_CANCELLED", null));

        assertTrue(alerts.posted.isEmpty());
    }

    @Test
    public void buyerKindsAreIgnoredForAnOwner() {
        signIn(Role.OWNER);

        handler.handle(data("ORDER_STATUS", "PREPARING"));

        assertTrue(trackerSink.events.isEmpty());
        assertTrue(alerts.posted.isEmpty());
    }

    @Test
    public void everythingIsIgnoredWhenSignedOut() {
        store.saveRole(UID, Role.OWNER);

        handler.handle(data("NEW_ORDER", null));
        handler.handle(data("ORDER_STATUS", "PREPARING"));

        assertTrue(alerts.posted.isEmpty());
        assertTrue(trackerSink.events.isEmpty());
    }

    @Test
    public void everythingIsIgnoredWhenTheRoleIsNotKnownYet() {
        auth.setSignedIn(UID, "a@b.c");

        handler.handle(data("NEW_ORDER", null));
        handler.handle(data("ORDER_STATUS", "PREPARING"));

        assertTrue(alerts.posted.isEmpty());
        assertTrue(trackerSink.events.isEmpty());
    }

    @Test
    public void aRoleRememberedForAnotherUserDoesNotCount() {
        auth.setSignedIn("someone-else", "x@y.z");
        store.saveRole(UID, Role.OWNER);

        handler.handle(data("NEW_ORDER", null));

        assertTrue(alerts.posted.isEmpty());
    }

    @Test
    public void garbageNeverThrows() {
        signIn(Role.OWNER);

        handler.handle((Map<String, String>) null);
        handler.handle(new HashMap<>());
        handler.handle(data("NOPE", "WHAT"));
        Map<String, String> noId = data("NEW_ORDER", null);
        noId.remove("orderId");
        handler.handle(noId);
        handler.handle(data("ORDER_STATUS", "TELEPORTED"));

        assertTrue(alerts.posted.isEmpty());
        assertTrue(trackerSink.events.isEmpty());
    }
}
