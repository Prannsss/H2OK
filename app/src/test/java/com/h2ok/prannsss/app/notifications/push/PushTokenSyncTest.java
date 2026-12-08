package com.h2ok.prannsss.app.notifications.push;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeDeviceIdProvider;
import com.h2ok.prannsss.app.data.fake.FakeDeviceRepository;
import com.h2ok.prannsss.app.domain.model.DeviceRegistration;
import com.h2ok.prannsss.app.domain.model.Role;

import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public class PushTokenSyncTest {

    private static final String UID = "uid-1";

    private FakeAuthRepository auth;
    private FakeDeviceRepository devices;
    private PushFakes.FakeTokenSource tokens;
    private PushFakes.FakeRoleSource roles;
    private PushFakes.MemoryStore store;
    private PushFakes.ManualExecutor executor;
    private MutableClock clock;
    private List<String> log;
    private PushTokenSync sync;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        devices = new FakeDeviceRepository() {
            @Override
            public void unregister(String deviceId, com.h2ok.prannsss.app.core.Callback<Void> callback) {
                log.add("unregister");
                super.unregister(deviceId, callback);
            }
        };
        log = new ArrayList<>();
        tokens = new PushFakes.FakeTokenSource(log);
        roles = new PushFakes.FakeRoleSource();
        store = new PushFakes.MemoryStore();
        executor = new PushFakes.ManualExecutor();
        clock = new MutableClock();
        sync = newSync("1.0.0");
    }

    private PushTokenSync newSync(String version) {
        return new PushTokenSync(auth, devices, new FakeDeviceIdProvider("device-1"), tokens, roles, store,
                executor, clock, version);
    }

    private void signIn(Role role) {
        auth.setSignedIn(UID, "a@b.c");
        devices.setSignedInUid(UID);
        roles.role = role;
    }

    @Test
    public void registersAfterSignInWithRoleTokenAndVersion() {
        signIn(Role.BUYER);

        sync.start();

        assertEquals(1, devices.getRegisterCalls().size());
        DeviceRegistration saved = devices.getRegisterCalls().get(0);
        assertEquals(UID, saved.getUid());
        assertEquals("device-1", saved.getDeviceId());
        assertEquals("token-1", saved.getToken());
        assertEquals(Role.BUYER, saved.getRole());
        assertEquals("1.0.0", saved.getAppVersion());
    }

    @Test
    public void ownerRoleIsRegisteredAsOwner() {
        signIn(Role.OWNER);

        sync.refresh();

        assertEquals(Role.OWNER, devices.getRegisterCalls().get(0).getRole());
    }

    @Test
    public void doesNothingWhenSignedOut() {
        sync.start();
        sync.onNewToken("t");

        assertTrue(devices.getRegisterCalls().isEmpty());
        assertEquals(0, tokens.fetchCount);
    }

    @Test
    public void skipsWhenTheRoleIsUnknown() {
        signIn(null);

        sync.start();

        assertTrue(devices.getRegisterCalls().isEmpty());
        assertEquals(0, tokens.fetchCount);
    }

    @Test
    public void skipsWhenNoTokenIsAvailable() {
        signIn(Role.BUYER);
        tokens.fail = true;

        sync.start();

        assertTrue(devices.getRegisterCalls().isEmpty());
        assertNull(store.registered);
    }

    @Test
    public void doesNotRegisterTheSameThingTwice() {
        signIn(Role.BUYER);

        sync.start();
        sync.refresh();
        sync.refresh();

        assertEquals(1, devices.getRegisterCalls().size());
    }

    @Test
    public void aNewTokenIsRegistered() {
        signIn(Role.BUYER);
        sync.start();

        sync.onNewToken("token-2");

        assertEquals(2, devices.getRegisterCalls().size());
        assertEquals("token-2", devices.getRegisterCalls().get(1).getToken());
    }

    @Test
    public void aNewAppVersionIsRegisteredAgain() {
        signIn(Role.BUYER);
        sync.start();

        newSync("1.1.0").start();

        assertEquals(2, devices.getRegisterCalls().size());
        assertEquals("1.1.0", devices.getRegisterCalls().get(1).getAppVersion());
    }

    @Test
    public void aDifferentUserIsRegisteredAgain() {
        signIn(Role.BUYER);
        sync.start();
        auth.setSignedIn("uid-2", "x@y.z");

        sync.refresh();

        assertEquals(2, devices.getRegisterCalls().size());
        assertEquals("uid-2", devices.getRegisterCalls().get(1).getUid());
    }

    @Test
    public void aFailedRegistrationIsRetriedOnTheNextStart() {
        signIn(Role.BUYER);
        devices.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));
        sync.start();
        assertNull(store.registered);

        devices.setFailure(null);
        sync.start();

        assertEquals(2, devices.getRegisterCalls().size());
        assertTrue(store.isRegistered(UID, "token-1", Role.BUYER, "1.0.0"));
    }

    @Test
    public void theRoleIsLookedUpOnlyOnce() {
        signIn(Role.OWNER);

        sync.start();
        sync.onNewToken("t2");

        assertEquals(1, roles.resolveCount);
        assertEquals(Role.OWNER, store.getRole(UID));
    }

    @Test
    public void aTokenThatArrivesDuringASyncIsNotLost() {
        signIn(Role.BUYER);
        tokens.holdFetch = true;
        sync.start();

        sync.onNewToken("token-2");
        assertTrue(devices.getRegisterCalls().isEmpty());
        tokens.held.onResult(com.h2ok.prannsss.app.core.Result.success("token-1"));

        assertEquals(2, devices.getRegisterCalls().size());
        assertEquals("token-2", devices.getRegisterCalls().get(1).getToken());
    }

    @Test
    public void aLostSyncDoesNotBlockForever() {
        signIn(Role.BUYER);
        tokens.holdFetch = true;
        sync.start();
        tokens.holdFetch = false;

        sync.refresh();
        assertTrue(devices.getRegisterCalls().isEmpty());
        clock.advanceMillis(PushTokenSync.STALE_SYNC_MILLIS + 1);
        sync.refresh();

        assertEquals(1, devices.getRegisterCalls().size());
    }

    @Test
    public void signOutUnregistersThenDeletesTheTokenThenProceeds() {
        signIn(Role.BUYER);
        sync.start();
        List<String> order = new ArrayList<>();

        sync.beforeSignOut(() -> {
            order.add("proceed");
            order.addAll(log);
        });

        assertEquals(1, devices.getUnregisterCalls().size());
        assertEquals("device-1", devices.getUnregisterCalls().get(0));
        assertEquals(List.of("unregister", "deleteToken"), log);
        assertEquals("proceed", order.get(0));
        assertEquals(1, tokens.deleteCount);
        assertEquals(1, store.clearCount);
    }

    @Test
    public void signOutStillProceedsWhenUnregisterFails() {
        signIn(Role.BUYER);
        devices.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));
        int[] proceeded = {0};

        sync.beforeSignOut(() -> proceeded[0]++);

        assertEquals(1, proceeded[0]);
        assertEquals(1, tokens.deleteCount);
    }

    @Test
    public void signOutProceedsAfterTheWaitWhenTheAnswerNeverComes() {
        signIn(Role.BUYER);
        FakeDeviceRepository silent = new FakeDeviceRepository() {
            @Override
            public void unregister(String deviceId, com.h2ok.prannsss.app.core.Callback<Void> callback) {
                // Offline Firestore: the delete is queued and never answers.
            }
        };
        PushTokenSync offline = new PushTokenSync(auth, silent, new FakeDeviceIdProvider("device-1"), tokens,
                roles, store, executor, clock, "1.0.0");
        int[] proceeded = {0};

        offline.beforeSignOut(() -> proceeded[0]++);
        assertEquals(0, proceeded[0]);
        executor.runAll();

        assertEquals(1, proceeded[0]);
        assertEquals(1, tokens.deleteCount);
    }

    @Test
    public void signOutRunsProceedExactlyOnce() {
        signIn(Role.BUYER);
        int[] proceeded = {0};

        sync.beforeSignOut(() -> proceeded[0]++);
        executor.runAll();

        assertEquals(1, proceeded[0]);
        assertEquals(1, tokens.deleteCount);
    }

    @Test
    public void signOutWhenNobodyIsSignedInJustProceeds() {
        int[] proceeded = {0};

        sync.beforeSignOut(() -> proceeded[0]++);

        assertEquals(1, proceeded[0]);
        assertEquals(0, tokens.deleteCount);
        assertTrue(devices.getUnregisterCalls().isEmpty());
    }

    @Test
    public void afterSignOutTheNextSignInRegistersAgain() {
        signIn(Role.BUYER);
        sync.start();
        sync.beforeSignOut(() -> auth.signOut());

        signIn(Role.BUYER);
        sync.start();

        assertEquals(2, devices.getRegisterCalls().size());
    }

    private static final class MutableClock extends Clock {
        private long millis = Instant.parse("2026-12-01T00:00:00Z").toEpochMilli();

        void advanceMillis(long value) {
            millis += value;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(millis);
        }
    }
}
