package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PermissionPromptPolicyTest {

    private static final class FakePrefs implements NotificationPermissionPrefs {
        private boolean prompted;

        @Override
        public boolean wasPrompted() {
            return prompted;
        }

        @Override
        public void markPrompted() {
            prompted = true;
        }
    }

    @Test
    public void showsTheCardTheFirstTimeOnAndroid13() {
        PermissionPromptPolicy policy = new PermissionPromptPolicy(new FakePrefs(), true, () -> false);

        assertTrue(policy.shouldShowCard());
    }

    @Test
    public void neverShowsBeforeAndroid13() {
        PermissionPromptPolicy policy = new PermissionPromptPolicy(new FakePrefs(), false, () -> false);

        assertFalse(policy.shouldShowCard());
    }

    @Test
    public void neverShowsWhenAlreadyGranted() {
        PermissionPromptPolicy policy = new PermissionPromptPolicy(new FakePrefs(), true, () -> true);

        assertFalse(policy.shouldShowCard());
    }

    @Test
    public void turnOnOpensTheSystemDialogAndRetiresTheCard() {
        FakePrefs prefs = new FakePrefs();
        PermissionPromptPolicy policy = new PermissionPromptPolicy(prefs, true, () -> false);

        assertTrue(policy.onTurnOn());
        assertTrue(prefs.wasPrompted());
        assertFalse(policy.shouldShowCard());
    }

    @Test
    public void notNowRetiresTheCardWithoutAskingTheSystem() {
        FakePrefs prefs = new FakePrefs();
        PermissionPromptPolicy policy = new PermissionPromptPolicy(prefs, true, () -> false);

        policy.onNotNow();

        assertTrue(prefs.wasPrompted());
        assertFalse(policy.shouldShowCard());
    }

    @Test
    public void aDenialIsNeverNaggedAboutAgain() {
        FakePrefs prefs = new FakePrefs();
        new PermissionPromptPolicy(prefs, true, () -> false).onTurnOn();

        // Another screen builds a new policy over the same stored flag; the permission is still denied.
        PermissionPromptPolicy later = new PermissionPromptPolicy(prefs, true, () -> false);

        assertFalse(later.shouldShowCard());
    }

    @Test
    public void turnOnWhenAlreadyGrantedDoesNotOpenTheDialog() {
        PermissionPromptPolicy policy = new PermissionPromptPolicy(new FakePrefs(), true, () -> true);

        assertFalse(policy.onTurnOn());
    }
}
