package com.h2ok.prannsss.app.notifications;

import static com.h2ok.prannsss.app.notifications.AlertFixtures.note;
import static com.h2ok.prannsss.app.notifications.AlertFixtures.order;
import static com.h2ok.prannsss.app.notifications.LowStockFixtures.item;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.OrderStatus;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Each alerter posts through the filter: a kind (or the master) switched off posts nothing. */
public class NotificationSwitchesPostingTest {

    private static final Instant NOW = Instant.parse("2026-12-02T01:00:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final FakeNotificationPrefs prefs = new FakeNotificationPrefs();
    private final AlertFixtures.RecordingSink recorded = new AlertFixtures.RecordingSink();
    private AlertSink sink;

    @Before
    public void setUp() {
        sink = new FilteringAlertSink(recorded, prefs);
    }

    private AlertEngine engine() {
        return new AlertEngine(sink, () -> true, new AlertFixtures.PlainTexts(), id -> false);
    }

    private LowStockAlerter lowStock() {
        return new LowStockAlerter(new LowStockFixtures.MemoryPrefs(), sink, () -> true,
                new LowStockFixtures.PlainTexts());
    }

    private MaintenanceReminderAlerter maintenance() {
        return new MaintenanceReminderAlerter(sink, () -> true, new MaintenanceReminderTexts() {
            @NonNull
            @Override
            public String title(@NonNull List<MaintenanceTask> tasks) {
                return "Due " + tasks.size();
            }

            @NonNull
            @Override
            public String body(@NonNull List<MaintenanceTask> tasks) {
                return tasks.get(0).getName();
            }
        });
    }

    private static MaintenanceTask dueTask() {
        return new MaintenanceTask.Builder().id("t1").name("Filter change").intervalDays(30)
                .nextDue(LocalDate.of(2026, 12, 2)).createdAt(NOW).updatedAt(NOW).build();
    }

    private void ownerOrderArrives(AlertEngine engine) {
        engine.onOwnerQueue(List.of());
        engine.onOwnerQueue(List.of(order("n", 1, OrderStatus.PENDING)));
    }

    private void buyerUpdateArrives(AlertEngine engine) {
        engine.onBuyerInbox(List.of());
        engine.onBuyerInbox(List.of(note("n", false, 0)));
    }

    @Test
    public void everythingPostsWhileEverySwitchIsOn() {
        AlertEngine engine = engine();
        ownerOrderArrives(engine);
        buyerUpdateArrives(engine);
        assertEquals(1, lowStock().check(List.of(item("caps", "Caps", 12, 50))));
        assertEquals(1, maintenance().announce(List.of(dueTask())));

        assertEquals(4, recorded.posted.size());
    }

    @Test
    public void newOrdersOffPostsNoOwnerOrderAlertButTheRestStillPost() {
        prefs.setTypeEnabled(NotificationType.NEW_ORDERS, false);
        AlertEngine engine = engine();

        ownerOrderArrives(engine);
        lowStock().check(List.of(item("caps", "Caps", 12, 50)));

        assertEquals(1, recorded.posted.size());
        assertEquals(AlertTarget.OWNER_INVENTORY, recorded.posted.get(0).getTarget());
    }

    @Test
    public void lowStockOffPostsNoLowStockAlert() {
        prefs.setTypeEnabled(NotificationType.LOW_STOCK, false);

        lowStock().check(List.of(item("caps", "Caps", 12, 50)));
        maintenance().announce(List.of(dueTask()));

        assertEquals(1, recorded.posted.size());
        assertEquals(AlertTarget.OWNER_MAINTENANCE, recorded.posted.get(0).getTarget());
    }

    @Test
    public void maintenanceOffPostsNoMaintenanceReminder() {
        prefs.setTypeEnabled(NotificationType.MAINTENANCE, false);

        maintenance().announce(List.of(dueTask()));
        lowStock().check(List.of(item("caps", "Caps", 12, 50)));

        assertEquals(1, recorded.posted.size());
        assertEquals(AlertTarget.OWNER_INVENTORY, recorded.posted.get(0).getTarget());
    }

    @Test
    public void orderUpdatesOffPostsNoBuyerOrderAlert() {
        prefs.setTypeEnabled(NotificationType.ORDER_UPDATES, false);

        buyerUpdateArrives(engine());

        assertTrue(recorded.posted.isEmpty());
    }

    @Test
    public void deliveryRemindersOffDropsTheReminderButNotTheOrderAlert() {
        prefs.setTypeEnabled(NotificationType.DELIVERY_REMINDERS, false);
        AlertMessage reminder = new AlertMessage(NotificationChannelId.REMINDERS, AlertTarget.BUYER_SCHEDULES,
                null, "Delivery tomorrow", "body", 1);
        AlertMessage update = new AlertMessage(NotificationChannelId.ORDERS, AlertTarget.BUYER_TRACKING,
                "o1", "On the way", "body", 2);

        sink.post(reminder);
        sink.post(update);

        assertEquals(List.of(update), recorded.posted);
    }

    @Test
    public void theMasterSwitchOffPostsNothingAtAll() {
        prefs.setMasterEnabled(false);
        AlertEngine engine = engine();

        ownerOrderArrives(engine);
        buyerUpdateArrives(engine);
        lowStock().check(List.of(item("caps", "Caps", 12, 50)));
        maintenance().announce(List.of(dueTask()));
        sink.post(new AlertMessage(NotificationChannelId.REMINDERS, AlertTarget.BUYER_SCHEDULES, null, "t", "b", 1));

        assertTrue(recorded.posted.isEmpty());
    }

    @Test
    public void switchingTheMasterBackOnPostsAgain() {
        prefs.setMasterEnabled(false);
        maintenance().announce(List.of(dueTask()));
        prefs.setMasterEnabled(true);

        maintenance().announce(List.of(dueTask()));

        assertEquals(1, recorded.posted.size());
    }
}
