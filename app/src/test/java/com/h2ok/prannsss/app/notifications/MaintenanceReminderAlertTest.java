package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.ui.owner.OwnerActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** The maintenance reminder notification: what is posted, its words and where a tap leads. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class MaintenanceReminderAlertTest {

    private static final Instant NOW = Instant.parse("2026-12-02T01:00:00Z");

    private final Context context = ApplicationProvider.getApplicationContext();
    private final List<AlertMessage> posted = new ArrayList<>();
    private boolean canPost = true;

    private static MaintenanceTask task(String name, LocalDate nextDue) {
        return new MaintenanceTask.Builder().id(name).name(name).intervalDays(30).nextDue(nextDue)
                .createdAt(NOW).updatedAt(NOW).build();
    }

    private MaintenanceReminderAlerter alerter() {
        return new MaintenanceReminderAlerter(posted::add, () -> canPost,
                new ResourceMaintenanceReminderTexts(context));
    }

    @Test
    public void oneDueTaskIsNamedInTheTitle() {
        int announced = alerter().announce(List.of(task("Filter change", LocalDate.of(2026, 12, 2))));

        assertEquals(1, announced);
        assertEquals(1, posted.size());
        assertEquals("Maintenance due: Filter change", posted.get(0).getTitle());
        assertEquals(NotificationChannelId.STOCK_MAINTENANCE, posted.get(0).getChannel());
        assertEquals(AlertTarget.OWNER_MAINTENANCE, posted.get(0).getTarget());
    }

    @Test
    public void severalDueTasksAreCountedAndListedOneLineEach() {
        alerter().announce(List.of(task("Filter change", LocalDate.of(2026, 11, 28)),
                task("Sanitation", LocalDate.of(2026, 12, 2))));

        assertEquals(1, posted.size());
        assertEquals("2 maintenance tasks due", posted.get(0).getTitle());
        assertEquals("Filter change, due Nov 28\nSanitation, due Dec 2", posted.get(0).getBody());
    }

    @Test
    public void aLaterReminderReplacesTheEarlierOneInsteadOfPilingUp() {
        alerter().announce(List.of(task("Filter change", LocalDate.of(2026, 12, 2))));
        alerter().announce(List.of(task("Sanitation", LocalDate.of(2026, 12, 3))));

        assertEquals(posted.get(0).getNotificationId(), posted.get(1).getNotificationId());
    }

    @Test
    public void nothingIsPostedWithoutDueTasksOrWithoutPermission() {
        assertEquals(0, alerter().announce(List.of()));
        canPost = false;
        assertEquals(0, alerter().announce(List.of(task("Filter change", LocalDate.of(2026, 12, 2)))));

        assertTrue(posted.isEmpty());
    }

    @Test
    public void aTapOpensTheOwnerActivityOnMaintenance() {
        AlertMessage message = new AlertMessage(NotificationChannelId.STOCK_MAINTENANCE,
                AlertTarget.OWNER_MAINTENANCE, null, "t", "b", 1);

        Intent intent = NotificationIntents.forAlert(context, message);

        assertEquals(OwnerActivity.class.getName(), intent.getComponent().getClassName());
        assertTrue(NotificationIntents.opensOwnerMaintenance(intent));
        assertFalse(NotificationIntents.opensOwnerInventory(intent));
        assertFalse(NotificationIntents.opensOwnerOrders(intent));
    }

    @Test
    public void consumeRemovesTheMaintenanceExtra() {
        Intent intent = NotificationIntents.forAlert(context, new AlertMessage(
                NotificationChannelId.STOCK_MAINTENANCE, AlertTarget.OWNER_MAINTENANCE, null, "t", "b", 1));

        NotificationIntents.consume(intent);

        assertFalse(NotificationIntents.opensOwnerMaintenance(intent));
    }

    @Test
    public void theReminderChannelIsNotLoud() {
        assertEquals("stock_maintenance", NotificationChannelId.STOCK_MAINTENANCE.getId());
        assertFalse(NotificationChannelId.STOCK_MAINTENANCE.isHighImportance());
    }

    @Test
    public void emptyTextsAreRefused() {
        ResourceMaintenanceReminderTexts texts = new ResourceMaintenanceReminderTexts(context);

        assertThrows(IllegalArgumentException.class, () -> texts.title(List.of()));
    }
}
