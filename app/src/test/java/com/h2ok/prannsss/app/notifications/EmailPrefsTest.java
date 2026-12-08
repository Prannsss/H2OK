package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.EnumSet;
import java.util.Set;

/** The Stage 8d email switches: on by default, independent of the master switch, kept on this phone. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class EmailPrefsTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final Context context = ApplicationProvider.getApplicationContext();

    @Test
    public void everyEmailIsOnByDefault() {
        context.getSharedPreferences("h2ok_notification_switches", Context.MODE_PRIVATE).edit().clear().commit();
        SharedPreferencesNotificationPrefs prefs = new SharedPreferencesNotificationPrefs(context);

        for (EmailType type : EmailType.values()) {
            assertTrue(type.name(), prefs.getSettings().isEmailEnabled(type));
        }
        assertEquals(NotificationSettings.allOn(), prefs.getSettings());
    }

    @Test
    public void anEmailSwitchedOffStaysOffAfterARestartAndTheOtherStaysOn() {
        context.getSharedPreferences("h2ok_notification_switches", Context.MODE_PRIVATE).edit().clear().commit();
        new SharedPreferencesNotificationPrefs(context).setEmailEnabled(EmailType.ON_THE_WAY, false);

        SharedPreferencesNotificationPrefs restarted = new SharedPreferencesNotificationPrefs(context);

        assertFalse(restarted.getSettings().isEmailEnabled(EmailType.ON_THE_WAY));
        assertTrue(restarted.getSettings().isEmailEnabled(EmailType.DELIVERED));
        assertFalse(restarted.observe().getValue().isEmailEnabled(EmailType.ON_THE_WAY));
    }

    @Test
    public void emailsDoNotFollowTheMasterSwitchOrTheKinds() {
        NotificationSettings settings = NotificationSettings.allOn().withMaster(false)
                .withType(NotificationType.ORDER_UPDATES, false);

        assertTrue(settings.isEmailEnabled(EmailType.ON_THE_WAY));
        assertFalse(settings.isAllowed(NotificationType.ORDER_UPDATES));
    }

    @Test
    public void changingAnEmailMakesDifferentSettings() {
        NotificationSettings on = NotificationSettings.allOn();
        NotificationSettings off = on.withEmail(EmailType.DELIVERED, false);

        assertNotEquals(on, off);
        assertNotEquals(on.hashCode(), off.hashCode());
        assertEquals(on, off.withEmail(EmailType.DELIVERED, true));
        assertTrue(on.isEmailEnabled(EmailType.DELIVERED));
    }

    @Test
    public void theOldTwoArgumentConstructorKeepsEveryEmailOn() {
        NotificationSettings settings = new NotificationSettings(true, Set.of(NotificationType.NEW_ORDERS));

        assertEquals(EmailPrefs.allOn(), settings.getEmail());
        assertEquals(EmailPrefs.allOn().with(EmailType.ON_THE_WAY, false),
                new EmailPrefs(EnumSet.of(EmailType.DELIVERED)));
    }
}
