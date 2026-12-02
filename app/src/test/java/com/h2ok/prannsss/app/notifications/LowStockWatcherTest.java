package com.h2ok.prannsss.app.notifications;

import static com.h2ok.prannsss.app.notifications.LowStockFixtures.item;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.work.LowStockScheduler;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class LowStockWatcherTest {

    private static final String OWNER = "owner1";
    private static final String BUYER = "buyer1";

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeInventoryRepository inventory;
    private AlertFixtures.RecordingSink sink;
    private LowStockFixtures.MemoryPrefs prefs;
    private RecordingScheduler scheduler;
    private LowStockWatcher watcher;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        FakeUserRepository users = new FakeUserRepository();
        users.setProfile(profile(OWNER, Role.OWNER));
        users.setProfile(profile(BUYER, Role.BUYER));
        inventory = new FakeInventoryRepository();
        sink = new AlertFixtures.RecordingSink();
        prefs = new LowStockFixtures.MemoryPrefs();
        scheduler = new RecordingScheduler();
        LowStockAlerter alerter = new LowStockAlerter(prefs, sink, () -> true, new LowStockFixtures.PlainTexts());
        watcher = new LowStockWatcher(auth, users, inventory, alerter, scheduler, new FakeNotificationPrefs());
    }

    private static UserProfile profile(String uid, Role role) {
        return UserProfile.builder().uid(uid).role(role).fullName("Test User").email(uid + "@x.com").build();
    }

    @Test
    public void ownerIsToldAboutAnItemThatDropsWhileTheAppRuns() {
        inventory.putItem(item("caps", "Caps", 100, 50));
        auth.setSignedIn(OWNER, "o@x.com");
        watcher.refresh();
        assertTrue(watcher.isWatching());
        assertTrue(sink.posted.isEmpty());

        inventory.putItem(item("caps", "Caps", 12, 50));

        assertEquals(1, sink.posted.size());
        assertEquals("Low stock: Caps", sink.posted.get(0).getTitle());
    }

    @Test
    public void ownerIsToldOnceForItemsAlreadyLowWhenWatchingStarts() {
        inventory.putItem(item("caps", "Caps", 1, 50));
        auth.setSignedIn(OWNER, "o@x.com");

        watcher.refresh();
        watcher.refresh();
        inventory.putItem(item("caps", "Caps", 0, 50));

        assertEquals(1, sink.posted.size());
    }

    @Test
    public void itNotifiesAgainAfterTheItemRecoveredAndDroppedAgain() {
        auth.setSignedIn(OWNER, "o@x.com");
        watcher.refresh();

        inventory.putItem(item("caps", "Caps", 12, 50));
        inventory.putItem(item("caps", "Caps", 500, 50));
        inventory.putItem(item("caps", "Caps", 12, 50));

        assertEquals(2, sink.posted.size());
    }

    @Test
    public void severalItemsDroppingTogetherAreOneNotification() {
        auth.setSignedIn(OWNER, "o@x.com");
        watcher.refresh();
        inventory.putItem(item("caps", "Caps", 100, 50));
        inventory.putItem(item("film", "Film", 100, 5));

        inventory.putItem(item("caps", "Caps", 1, 50));
        inventory.putItem(item("film", "Film", 1, 5));

        assertEquals(2, sink.posted.size());
        assertEquals("Low stock: Film", sink.posted.get(1).getTitle());
    }

    @Test
    public void ownerGetsTheDailyBackgroundCheckQueuedOnce() {
        auth.setSignedIn(OWNER, "o@x.com");

        watcher.refresh();
        watcher.refresh();

        assertEquals(1, scheduler.enqueued);
        assertEquals(0, scheduler.cancelled);
    }

    @Test
    public void aBuyerIsNeverNotifiedNorScheduled() {
        inventory.putItem(item("caps", "Caps", 1, 50));
        auth.setSignedIn(BUYER, "b@x.com");

        watcher.refresh();
        inventory.putItem(item("caps", "Caps", 0, 50));

        assertFalse(watcher.isWatching());
        assertTrue(sink.posted.isEmpty());
        assertEquals(0, scheduler.enqueued);
    }

    @Test
    public void signingOutStopsWatchingAndCancelsTheBackgroundCheckOnce() {
        auth.setSignedIn(OWNER, "o@x.com");
        watcher.refresh();
        auth.setSignedIn(null, null);

        watcher.refresh();
        watcher.refresh();
        inventory.putItem(item("caps", "Caps", 1, 50));

        assertFalse(watcher.isWatching());
        assertTrue(sink.posted.isEmpty());
        assertEquals(1, scheduler.cancelled);
    }

    @Test
    public void aBuyerSigningInAfterTheOwnerStopsTheAlertsOnThatPhone() {
        auth.setSignedIn(OWNER, "o@x.com");
        watcher.refresh();
        auth.setSignedIn(BUYER, "b@x.com");

        watcher.refresh();
        inventory.putItem(item("caps", "Caps", 1, 50));

        assertFalse(watcher.isWatching());
        assertTrue(sink.posted.isEmpty());
    }

    private static final class RecordingScheduler implements LowStockScheduler {
        int enqueued;
        int cancelled;

        @Override
        public void enqueueDaily() {
            enqueued++;
        }

        @Override
        public void cancel() {
            cancelled++;
        }
    }
}
