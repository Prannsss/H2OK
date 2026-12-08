package com.h2ok.prannsss.app.notifications.push;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.notifications.NotificationChannelId;
import com.h2ok.prannsss.app.notifications.NotificationChannels;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SystemTrackerSinkTest {

    private Application app;
    private NotificationManager manager;
    private SystemTrackerSink sink;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        NotificationChannels.createAll(app);
        manager = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
        sink = new SystemTrackerSink(app);
    }

    private Notification only() {
        assertEquals(1, shadowOf(manager).getAllNotifications().size());
        return shadowOf(manager).getAllNotifications().get(0);
    }

    @Test
    public void showsOneUpdatableDismissibleProgressNotification() {
        sink.show("o1", "Preparing · WR-0142", "body", 2, 4, false);
        sink.show("o1", "Out for delivery · WR-0142", "body", 3, 4, false);

        Notification notification = only();
        assertEquals(NotificationChannelId.ORDERS.getId(), notification.getChannelId());
        assertEquals("Out for delivery · WR-0142", notification.extras.getString(Notification.EXTRA_TITLE));
        assertEquals(4, notification.extras.getInt(Notification.EXTRA_PROGRESS_MAX));
        assertEquals(3, notification.extras.getInt(Notification.EXTRA_PROGRESS));
        assertEquals(0, notification.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE) ? 1 : 0);
        assertEquals("not ongoing: the buyer can dismiss it", 0, notification.flags & Notification.FLAG_ONGOING_EVENT);
        assertTrue((notification.flags & Notification.FLAG_ONLY_ALERT_ONCE) != 0);
        assertEquals(R.drawable.ic_stat_h2ok, notification.getSmallIcon().getResId());
    }

    @Test
    public void theTapOpensTheTrackingScreenThroughAnImmutablePendingIntent() {
        sink.show("o1", "t", "b", 1, 4, false);

        PendingIntent open = only().contentIntent;

        assertTrue((shadowOf(open).getFlags() & PendingIntent.FLAG_IMMUTABLE) != 0);
        assertEquals("o1", shadowOf(open).getSavedIntent()
                .getStringExtra(com.h2ok.prannsss.app.notifications.NotificationIntents.EXTRA_ORDER_ID));
    }

    @Test
    public void onlyTheFinalStateRemovesItselfAfterATimeout() {
        sink.show("o1", "t", "b", 3, 4, false);
        assertEquals(0L, only().getTimeoutAfter());

        sink.show("o1", "Delivered · WR-0142", "b", 4, 4, true);

        assertEquals(SystemTrackerSink.FINISHED_TIMEOUT_MILLIS, only().getTimeoutAfter());
    }

    @Test
    public void cancelRemovesTheTracker() {
        sink.show("o1", "t", "b", 1, 4, false);

        sink.cancel("o1");

        assertTrue(shadowOf(manager).getAllNotifications().isEmpty());
    }

    @Test
    public void eachOrderHasItsOwnNotification() {
        sink.show("o1", "t", "b", 1, 4, false);
        sink.show("o2", "t", "b", 1, 4, false);

        assertEquals(2, shadowOf(manager).getAllNotifications().size());
        assertNotEquals(BuyerOrderTracker.notificationId("o1"), BuyerOrderTracker.notificationId("o2"));
    }
}
