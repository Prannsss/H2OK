package com.h2ok.prannsss.app.notifications.push;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;

import androidx.test.core.app.ApplicationProvider;

import com.google.firebase.messaging.RemoteMessage;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.notifications.NotificationChannelId;
import com.h2ok.prannsss.app.notifications.NotificationChannels;
import com.h2ok.prannsss.app.notifications.NotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationType;

import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import dagger.hilt.android.testing.HiltTestApplication;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

import javax.inject.Inject;

/** The real messaging service on fakes: what a push does on a phone. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, application = HiltTestApplication.class)
public class H2OkMessagingServiceTest {

    private static final String UID = "uid-1";

    @Rule
    public HiltAndroidRule hiltRule = new HiltAndroidRule(this);

    @Inject
    AuthRepository auth;

    @Inject
    PushRegistrationStore store;

    @Inject
    NotificationPrefs prefs;

    private Application app;
    private NotificationManager manager;
    private H2OkMessagingService service;

    @Before
    public void setUp() {
        hiltRule.inject();
        app = ApplicationProvider.getApplicationContext();
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        NotificationChannels.createAll(app);
        manager = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
        ((FakeAuthRepository) auth).setSignedIn(UID, "a@b.c");
        service = Robolectric.setupService(H2OkMessagingService.class);
    }

    private static RemoteMessage newOrder() {
        return new RemoteMessage.Builder("h2ok@fcm")
                .addData("kind", "NEW_ORDER")
                .addData("orderId", "o1")
                .addData("orderNumber", "WR-0142")
                .addData("customerName", "Ana")
                .addData("title", "New order WR-0142")
                .addData("body", "2 x 5 gal delivery")
                .build();
    }

    private List<Notification> posted() {
        return shadowOf(manager).getAllNotifications();
    }

    @Test
    public void aNewOrderPushPostsExactlyOneNotificationOnTheOrdersChannel() {
        store.saveRole(UID, Role.OWNER);

        service.onMessageReceived(newOrder());

        assertEquals(1, posted().size());
        Notification notification = posted().get(0);
        assertEquals(NotificationChannelId.ORDERS.getId(), notification.getChannelId());
        assertEquals("New order WR-0142", notification.extras.getString(Notification.EXTRA_TITLE));
        assertNotNull(notification.contentIntent);
    }

    @Test
    public void theSameOrderPushedTwiceStaysOneNotification() {
        store.saveRole(UID, Role.OWNER);

        service.onMessageReceived(newOrder());
        service.onMessageReceived(newOrder());

        assertEquals(1, posted().size());
    }

    @Test
    public void withEveryPreferenceOffNothingIsPosted() {
        store.saveRole(UID, Role.OWNER);
        prefs.setMasterEnabled(false);

        service.onMessageReceived(newOrder());

        assertTrue(posted().isEmpty());
    }

    @Test
    public void withTheNewOrdersSwitchOffNothingIsPosted() {
        store.saveRole(UID, Role.OWNER);
        prefs.setTypeEnabled(NotificationType.NEW_ORDERS, false);

        service.onMessageReceived(newOrder());

        assertTrue(posted().isEmpty());
    }

    @Test
    public void aBuyerDoesNotGetAnOwnerPush() {
        store.saveRole(UID, Role.BUYER);

        service.onMessageReceived(newOrder());

        assertTrue(posted().isEmpty());
    }

    @Test
    public void nothingIsPostedWhenSignedOut() {
        store.saveRole(UID, Role.OWNER);
        ((FakeAuthRepository) auth).signOut();

        service.onMessageReceived(newOrder());

        assertTrue(posted().isEmpty());
    }

    @Test
    public void aStatusPushShowsADismissibleTrackerWithProgress() {
        store.saveRole(UID, Role.BUYER);

        service.onMessageReceived(new RemoteMessage.Builder("h2ok@fcm")
                .addData("kind", "ORDER_STATUS")
                .addData("orderId", "o1")
                .addData("orderNumber", "WR-0142")
                .addData("status", "OUT_FOR_DELIVERY")
                .build());

        assertEquals(1, posted().size());
        Notification tracker = posted().get(0);
        assertEquals("Out for delivery · WR-0142", tracker.extras.getString(Notification.EXTRA_TITLE));
        assertEquals(OrderTrackerPlan.TOTAL_STEPS, tracker.extras.getInt(Notification.EXTRA_PROGRESS_MAX));
        assertEquals(3, tracker.extras.getInt(Notification.EXTRA_PROGRESS));
        assertEquals(0, tracker.flags & Notification.FLAG_ONGOING_EVENT);
    }

    @Test
    public void aMalformedPushIsIgnoredWithoutCrashing() {
        store.saveRole(UID, Role.OWNER);

        service.onMessageReceived(new RemoteMessage.Builder("h2ok@fcm").addData("kind", "???").build());
        service.onMessageReceived(new RemoteMessage.Builder("h2ok@fcm").build());

        assertTrue(posted().isEmpty());
    }

    @Test
    public void theServiceIsDeclaredNotExportedAndListensForMessagingEvents() throws Exception {
        PackageManager packages = app.getPackageManager();

        ServiceInfo info = packages.getServiceInfo(new ComponentName(app, H2OkMessagingService.class), 0);
        assertFalse("the messaging service must not be exported", info.exported);

        List<ResolveInfo> handlers = packages.queryIntentServices(
                new Intent("com.google.firebase.MESSAGING_EVENT").setPackage(app.getPackageName()), 0);
        boolean found = false;
        for (ResolveInfo handler : handlers) {
            found |= H2OkMessagingService.class.getName().equals(handler.serviceInfo.name);
        }
        assertTrue("the service must handle com.google.firebase.MESSAGING_EVENT", found);
    }
}
