package com.h2ok.prannsss.app.work;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.schedule.Reminder;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.AlertTarget;
import com.h2ok.prannsss.app.notifications.NotificationChannelId;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ResourceReminderMessagesTest {

    private final Context context = ApplicationProvider.getApplicationContext();
    private final ResourceReminderMessages messages = new ResourceReminderMessages(context);

    private static Reminder reminder(Fulfilment fulfilment, String orderId, String window) {
        return new Reminder(Instant.parse("2026-11-30T11:00:00Z"), LocalDate.of(2026, 12, 1), "s1", orderId,
                fulfilment, window, List.of(new Reminder.Item("Round 5-gal · Purified", 3),
                        new Reminder.Item("Cap", 2)));
    }

    @Test
    public void deliveryReminderReadsLikeTheSpecExample() {
        AlertMessage message = messages.messageFor(reminder(Fulfilment.DELIVERY, null, "10:00–12:00"));

        assertEquals("Delivery tomorrow, 10:00 AM–12:00 PM", message.getTitle());
        assertEquals("3× Round 5-gal · Purified, 2× Cap", message.getBody());
        assertEquals(NotificationChannelId.REMINDERS, message.getChannel());
    }

    @Test
    public void fetchAndRefillHasItsOwnWording() {
        AlertMessage message = messages.messageFor(reminder(Fulfilment.FETCH_REFILL, null, "15:00–17:00"));

        assertEquals("Fetch & Refill tomorrow, 3:00 PM–5:00 PM", message.getTitle());
    }

    @Test
    public void aReminderWithoutAnOrderOpensTheSchedulesTab() {
        AlertMessage message = messages.messageFor(reminder(Fulfilment.DELIVERY, null, "10:00–12:00"));

        assertEquals(AlertTarget.BUYER_SCHEDULES, message.getTarget());
        assertNull(message.getOrderId());
    }

    @Test
    public void aReminderWithAnOrderOpensItsTracking() {
        AlertMessage message = messages.messageFor(reminder(Fulfilment.DELIVERY, "sched_s1_20261201", "10:00–12:00"));

        assertEquals(AlertTarget.BUYER_TRACKING, message.getTarget());
        assertEquals("sched_s1_20261201", message.getOrderId());
    }

    @Test
    public void theSameDeliveryAlwaysGetsTheSameNotificationId() {
        int first = messages.messageFor(reminder(Fulfilment.DELIVERY, null, "10:00–12:00")).getNotificationId();
        int again = messages.messageFor(reminder(Fulfilment.DELIVERY, "sched_s1_20261201", "10:00–12:00"))
                .getNotificationId();

        assertEquals(first, again);
    }

    @Test
    public void windowWordingFallsBackToTheRawTextWhenItIsNotTwoTimes() {
        assertEquals("anytime", ResourceReminderMessages.clockWindow("anytime"));
        assertEquals("morning–noon", ResourceReminderMessages.clockWindow("morning–noon"));
        assertEquals("12:00 AM–12:30 PM", ResourceReminderMessages.clockWindow("00:00–12:30"));
    }
}
