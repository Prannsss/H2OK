package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The notification switches: defaults, what survives a restart and how the master switch combines. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class NotificationPrefsTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final Context context = ApplicationProvider.getApplicationContext();

    private SharedPreferencesNotificationPrefs prefs() {
        return new SharedPreferencesNotificationPrefs(context);
    }

    @Test
    public void everySwitchIsOnByDefault() {
        SharedPreferencesNotificationPrefs prefs = prefs();

        assertTrue(prefs.getSettings().isMasterEnabled());
        for (NotificationType type : NotificationType.values()) {
            assertTrue(type.name(), prefs.getSettings().isTypeEnabled(type));
            assertTrue(type.name(), prefs.isAllowed(type));
        }
        assertEquals(NotificationSettings.allOn(), prefs.observe().getValue());
    }

    @Test
    public void aKindSwitchedOffStaysOffAfterARestartAndTheOthersStayOn() {
        prefs().setTypeEnabled(NotificationType.LOW_STOCK, false);

        SharedPreferencesNotificationPrefs restarted = prefs();

        assertFalse(restarted.isAllowed(NotificationType.LOW_STOCK));
        assertTrue(restarted.isAllowed(NotificationType.MAINTENANCE));
        assertTrue(restarted.isAllowed(NotificationType.NEW_ORDERS));
        assertTrue(restarted.isAllowed(NotificationType.DELIVERY_REMINDERS));
    }

    @Test
    public void theMasterSwitchOffBlocksEveryKindButKeepsTheirOwnState() {
        SharedPreferencesNotificationPrefs prefs = prefs();
        prefs.setTypeEnabled(NotificationType.MAINTENANCE, false);

        prefs.setMasterEnabled(false);

        SharedPreferencesNotificationPrefs restarted = prefs();
        assertFalse(restarted.getSettings().isMasterEnabled());
        for (NotificationType type : NotificationType.values()) {
            assertFalse(type.name(), restarted.isAllowed(type));
        }
        assertTrue(restarted.getSettings().isTypeEnabled(NotificationType.NEW_ORDERS));
        assertFalse(restarted.getSettings().isTypeEnabled(NotificationType.MAINTENANCE));

        restarted.setMasterEnabled(true);
        assertTrue(restarted.isAllowed(NotificationType.NEW_ORDERS));
        assertFalse(restarted.isAllowed(NotificationType.MAINTENANCE));
    }

    @Test
    public void observersSeeEachChange() {
        SharedPreferencesNotificationPrefs prefs = prefs();

        prefs.setTypeEnabled(NotificationType.ORDER_UPDATES, false);
        assertFalse(prefs.observe().getValue().isTypeEnabled(NotificationType.ORDER_UPDATES));

        prefs.setMasterEnabled(false);
        assertFalse(prefs.observe().getValue().isMasterEnabled());
    }

    @Test
    public void eachAlertTargetMapsToTheKindTheOwnerOrBuyerSwitches() {
        assertEquals(NotificationType.NEW_ORDERS, NotificationType.of(AlertTarget.OWNER_ORDERS));
        assertEquals(NotificationType.LOW_STOCK, NotificationType.of(AlertTarget.OWNER_INVENTORY));
        assertEquals(NotificationType.MAINTENANCE, NotificationType.of(AlertTarget.OWNER_MAINTENANCE));
        assertEquals(NotificationType.ORDER_UPDATES, NotificationType.of(AlertTarget.BUYER_TRACKING));
        assertEquals(NotificationType.DELIVERY_REMINDERS, NotificationType.of(AlertTarget.BUYER_SCHEDULES));
    }

    @Test
    public void theAudienceArgumentRoundTripsAndDefaultsToTheOwner() {
        assertEquals(NotificationType.Audience.BUYER,
                NotificationType.Audience.fromArgument(NotificationType.Audience.BUYER.toArgument()));
        assertEquals(NotificationType.Audience.OWNER,
                NotificationType.Audience.fromArgument(NotificationType.Audience.OWNER.toArgument()));
        assertEquals(NotificationType.Audience.OWNER, NotificationType.Audience.fromArgument(null));
    }
}
