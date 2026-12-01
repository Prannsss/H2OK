package com.h2ok.prannsss.app.notifications;

import static com.h2ok.prannsss.app.notifications.LowStockFixtures.item;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;
import java.util.Set;

public class LowStockAlerterTest {

    private final LowStockFixtures.MemoryPrefs prefs = new LowStockFixtures.MemoryPrefs();
    private final AlertFixtures.RecordingSink sink = new AlertFixtures.RecordingSink();
    private boolean canPost = true;
    private final LowStockAlerter alerter = new LowStockAlerter(prefs, sink, () -> canPost,
            new LowStockFixtures.PlainTexts());

    @Test
    public void announcesAnItemOnceWhenItDropsUnderItsLevel() {
        assertEquals(1, alerter.check(List.of(item("caps", "Caps", 12, 50))));

        assertEquals(1, sink.posted.size());
        AlertMessage message = sink.posted.get(0);
        assertEquals("Low stock: Caps", message.getTitle());
        assertEquals(NotificationChannelId.STOCK_ALERTS, message.getChannel());
        assertEquals(AlertTarget.OWNER_INVENTORY, message.getTarget());
        assertEquals(Set.of("caps"), prefs.getLowIds());
    }

    @Test
    public void staysQuietWhileTheItemStaysLowAndOnLaterChecks() {
        alerter.check(List.of(item("caps", "Caps", 12, 50)));

        assertEquals(0, alerter.check(List.of(item("caps", "Caps", 12, 50))));
        assertEquals(0, alerter.check(List.of(item("caps", "Caps", 3, 50))));

        assertEquals(1, sink.posted.size());
    }

    @Test
    public void anItemAlreadyLowAtTheFirstCheckIsAnnouncedOnceOnly() {
        List<com.h2ok.prannsss.app.domain.model.InventoryItem> items = List.of(item("caps", "Caps", 1, 50));

        alerter.check(items);
        alerter.check(items);

        assertEquals(1, sink.posted.size());
    }

    @Test
    public void announcesAgainAfterTheItemRecoveredAndDroppedAgain() {
        alerter.check(List.of(item("caps", "Caps", 12, 50)));
        alerter.check(List.of(item("caps", "Caps", 200, 50)));
        assertTrue(prefs.getLowIds().isEmpty());

        alerter.check(List.of(item("caps", "Caps", 20, 50)));

        assertEquals(2, sink.posted.size());
    }

    @Test
    public void itemsThatCrossTogetherShareOneNotification() {
        int announced = alerter.check(List.of(item("caps", "Caps", 12, 50), item("film", "Film", 1, 5),
                item("ok", "Fine", 100, 10)));

        assertEquals(2, announced);
        assertEquals(1, sink.posted.size());
        assertEquals("Low stock: 2 items", sink.posted.get(0).getTitle());
        assertEquals("Caps, Film", sink.posted.get(0).getBody());
    }

    @Test
    public void aSecondItemCrossingLaterAnnouncesOnlyTheNewOne() {
        alerter.check(List.of(item("caps", "Caps", 12, 50), item("film", "Film", 9, 5)));

        alerter.check(List.of(item("caps", "Caps", 12, 50), item("film", "Film", 1, 5)));

        assertEquals(2, sink.posted.size());
        assertEquals("Low stock: Film", sink.posted.get(1).getTitle());
    }

    @Test
    public void nothingIsPostedWhenNothingIsLow() {
        assertEquals(0, alerter.check(List.of(item("caps", "Caps", 60, 50))));

        assertTrue(sink.posted.isEmpty());
    }

    @Test
    public void withoutPermissionNothingIsPostedAndTheItemIsAnnouncedWhenItIsAllowed() {
        canPost = false;
        assertEquals(0, alerter.check(List.of(item("caps", "Caps", 12, 50))));
        assertTrue(sink.posted.isEmpty());
        assertTrue(prefs.getLowIds().isEmpty());

        canPost = true;
        assertEquals(1, alerter.check(List.of(item("caps", "Caps", 12, 50))));

        assertEquals(1, sink.posted.size());
    }

    @Test
    public void everyAlertUsesTheSameNotificationIdSoItReplacesTheEarlierOne() {
        alerter.check(List.of(item("caps", "Caps", 12, 50)));
        alerter.check(List.of(item("caps", "Caps", 12, 50), item("film", "Film", 1, 5)));

        assertEquals(sink.posted.get(0).getNotificationId(), sink.posted.get(1).getNotificationId());
    }
}
