package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.ui.buyer.BuyerActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The intents behind delivery reminders (Stage 6), kept apart from the Stage 5 alert intents. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ReminderIntentsTest {

    private final Context context = ApplicationProvider.getApplicationContext();

    @Test
    public void aReminderWithoutAnOrderOpensTheBuyerSchedulesTab() {
        AlertMessage message = new AlertMessage(NotificationChannelId.REMINDERS, AlertTarget.BUYER_SCHEDULES,
                null, "t", "b", 1);

        Intent intent = NotificationIntents.forAlert(context, message);

        assertEquals(BuyerActivity.class.getName(), intent.getComponent().getClassName());
        assertTrue(NotificationIntents.opensBuyerSchedules(intent));
        assertNull(NotificationIntents.trackingOrderId(intent));
        assertFalse(NotificationIntents.opensOwnerOrders(intent));
    }

    @Test
    public void aReminderWithAnOrderOpensItsTrackingNotTheTab() {
        AlertMessage message = new AlertMessage(NotificationChannelId.REMINDERS, AlertTarget.BUYER_TRACKING,
                "sched_s1_20261201", "t", "b", 1);

        Intent intent = NotificationIntents.forAlert(context, message);

        assertEquals("sched_s1_20261201", NotificationIntents.trackingOrderId(intent));
        assertFalse(NotificationIntents.opensBuyerSchedules(intent));
    }

    @Test
    public void consumingRemovesTheSchedulesRequest() {
        Intent intent = NotificationIntents.forAlert(context, new AlertMessage(NotificationChannelId.REMINDERS,
                AlertTarget.BUYER_SCHEDULES, null, "t", "b", 1));

        NotificationIntents.consume(intent);

        assertFalse(NotificationIntents.opensBuyerSchedules(intent));
    }
}
