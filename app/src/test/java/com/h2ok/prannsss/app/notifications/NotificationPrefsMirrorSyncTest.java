package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeNotificationPrefsMirror;

import org.junit.Rule;
import org.junit.Test;

/** The notification switches reach the profile mirror on sign-in and on every change. */
public class NotificationPrefsMirrorSyncTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final FakeNotificationPrefs prefs = new FakeNotificationPrefs();
    private final FakeAuthRepository auth = new FakeAuthRepository();
    private final FakeNotificationPrefsMirror mirror = new FakeNotificationPrefsMirror();
    private final NotificationPrefsMirrorSync sync = new NotificationPrefsMirrorSync(prefs, auth, mirror);

    @Test
    public void nothingIsWrittenWhileNobodyIsSignedIn() {
        sync.start();
        prefs.setMasterEnabled(false);

        assertEquals(0, mirror.getWriteCount());
    }

    @Test
    public void thePrefsAreWrittenOnceAfterSignIn() {
        sync.start();
        auth.setSignedIn("u1", "u1@x.com");

        sync.refresh();
        sync.refresh();
        sync.start();

        assertEquals(1, mirror.getWriteCount());
        assertEquals(NotificationSettings.allOn(), mirror.get("u1"));
    }

    @Test
    public void startingWhenAlreadySignedInWritesAtOnce() {
        auth.setSignedIn("u1", "u1@x.com");

        sync.start();

        assertEquals(1, mirror.getWriteCount());
    }

    @Test
    public void aChangedSwitchIsWrittenWithTheEmailSwitches() {
        auth.setSignedIn("u1", "u1@x.com");
        sync.start();

        prefs.setTypeEnabled(NotificationType.NEW_ORDERS, false);
        prefs.setEmailEnabled(EmailType.ON_THE_WAY, false);

        assertEquals(3, mirror.getWriteCount());
        NotificationSettings last = mirror.get("u1");
        assertEquals(false, last.isTypeEnabled(NotificationType.NEW_ORDERS));
        assertEquals(false, last.isEmailEnabled(EmailType.ON_THE_WAY));
        assertEquals(true, last.isEmailEnabled(EmailType.DELIVERED));
    }

    @Test
    public void aFailedWriteIsTriedAgainOnTheNextRefresh() {
        auth.setSignedIn("u1", "u1@x.com");
        mirror.setFailure(AppError.of(AppError.Kind.NOT_FOUND, "no profile yet"));
        sync.start();
        assertEquals(1, mirror.getWriteCount());
        assertNull(mirror.get("u1"));

        mirror.setFailure(null);
        sync.refresh();

        assertEquals(2, mirror.getWriteCount());
        assertEquals(NotificationSettings.allOn(), mirror.get("u1"));
        sync.refresh();
        assertEquals(2, mirror.getWriteCount());
    }

    @Test
    public void anotherUserSigningInGetsTheirOwnCopy() {
        auth.setSignedIn("u1", "u1@x.com");
        sync.start();

        auth.setSignedIn("u2", "u2@x.com");
        sync.refresh();

        assertEquals(2, mirror.getWriteCount());
        assertEquals(NotificationSettings.allOn(), mirror.get("u2"));
    }
}
