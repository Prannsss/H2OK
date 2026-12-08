package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.DeviceIdProvider;
import com.h2ok.prannsss.app.data.repo.DeviceRepository;
import com.h2ok.prannsss.app.domain.model.DeviceRegistration;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.ui.buyer.order.DelayedExecutor;

import java.time.Clock;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;

/**
 * Keeps this phone's push registration ({@code users/{uid}/devices/{deviceId}}) up to date.
 *
 * <p>{@link #refresh} (every app screen start) and {@link #onNewToken} (the token changed) register
 * the phone when someone is signed in and their role is known, unless exactly the same
 * (user, token, role, app version) was already saved successfully. A failed write (offline, refused) is
 * not remembered, so the next app start tries again. {@link #beforeSignOut} removes the registration and
 * the local token before the account signs out, but never holds the sign-out back for long.
 *
 * <p>All methods run on the main thread.
 */
@Singleton
public final class PushTokenSync implements PushSignOutStep {

    /** How long a sign-out waits for the registration to be removed before it goes ahead anyway. */
    static final long SIGN_OUT_WAIT_MILLIS = 3_000L;

    /** After this long a sync that never answered is considered lost, and a new one may start. */
    static final long STALE_SYNC_MILLIS = 60_000L;

    private static final long IDLE = -1L;

    private final AuthRepository auth;
    private final DeviceRepository devices;
    private final DeviceIdProvider deviceIds;
    private final PushTokenSource tokens;
    private final PushRoleSource roles;
    private final PushRegistrationStore store;
    private final DelayedExecutor delayed;
    private final Clock clock;
    private final String appVersion;

    private long busySince = IDLE;
    @Nullable
    private String pendingToken;

    /**
     * Creates the sync; nothing happens until {@link #start}, {@link #refresh} or {@link #onNewToken}.
     *
     * @param auth tells who is signed in
     * @param devices saves and removes the registration
     * @param deviceIds gives this install's id
     * @param tokens gives and deletes the push token
     * @param roles finds the role of the signed-in user
     * @param store remembers the last successful registration and the role
     * @param delayed runs the sign-out wait
     * @param clock the time source
     * @param appVersion the app version name
     */
    @Inject
    public PushTokenSync(@NonNull AuthRepository auth, @NonNull DeviceRepository devices,
            @NonNull DeviceIdProvider deviceIds, @NonNull PushTokenSource tokens, @NonNull PushRoleSource roles,
            @NonNull PushRegistrationStore store, @NonNull DelayedExecutor delayed, @NonNull Clock clock,
            @NonNull @Named("appVersion") String appVersion) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.deviceIds = Objects.requireNonNull(deviceIds, "deviceIds");
        this.tokens = Objects.requireNonNull(tokens, "tokens");
        this.roles = Objects.requireNonNull(roles, "roles");
        this.store = Objects.requireNonNull(store, "store");
        this.delayed = Objects.requireNonNull(delayed, "delayed");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.appVersion = Objects.requireNonNull(appVersion, "appVersion");
    }

    /** Registers the phone now when someone is signed in. Safe to call often. */
    @MainThread
    public void start() {
        refresh();
    }

    /** Registers the phone when someone is signed in and this exact registration is not saved yet. */
    @MainThread
    public void refresh() {
        sync(null);
    }

    /**
     * Registers the phone with a token Firebase just gave out.
     *
     * @param token the new push token, required
     */
    @MainThread
    public void onNewToken(@NonNull String token) {
        Objects.requireNonNull(token, "token");
        sync(token);
    }

    /**
     * Removes this phone's registration and local token, then runs {@code proceed} (the real sign-out).
     * {@code proceed} runs exactly once, as soon as the registration is removed, when that fails, or
     * after {@link #SIGN_OUT_WAIT_MILLIS} (offline), whichever comes first. The local token is deleted
     * on every path, without waiting for it.
     *
     * @param proceed the sign-out to run, required; it must still sign out when this phone is offline
     */
    @MainThread
    @Override
    public void beforeSignOut(@NonNull Runnable proceed) {
        Objects.requireNonNull(proceed, "proceed");
        String uid = auth.currentUid();
        if (uid == null) {
            proceed.run();
            return;
        }
        Exit exit = new Exit(proceed);
        exit.timeout = delayed.postDelayed(exit::finish, SIGN_OUT_WAIT_MILLIS);
        devices.unregister(deviceIds.getDeviceId(), result -> exit.finish());
    }

    private void sync(@Nullable String knownToken) {
        String uid = auth.currentUid();
        if (uid == null) {
            return;
        }
        if (busySince != IDLE && clock.millis() - busySince < STALE_SYNC_MILLIS) {
            if (knownToken != null) {
                pendingToken = knownToken; // Run again with it once the current sync is done.
            }
            return;
        }
        busySince = clock.millis();
        Role cached = store.getRole(uid);
        if (cached != null) {
            withRole(uid, cached, knownToken);
            return;
        }
        roles.resolve(uid, result -> {
            if (!result.isSuccess() || result.getValue() == null) {
                done(); // Role unknown: skip, try again at the next start.
                return;
            }
            store.saveRole(uid, result.getValue());
            withRole(uid, result.getValue(), knownToken);
        });
    }

    private void withRole(String uid, Role role, @Nullable String knownToken) {
        if (!uid.equals(auth.currentUid())) {
            done();
            return;
        }
        if (knownToken != null) {
            register(uid, role, knownToken);
            return;
        }
        tokens.fetch(result -> {
            if (result.isSuccess() && result.getValue() != null) {
                register(uid, role, result.getValue());
            } else {
                done();
            }
        });
    }

    private void register(String uid, Role role, String token) {
        if (!uid.equals(auth.currentUid()) || store.isRegistered(uid, token, role, appVersion)) {
            done();
            return;
        }
        DeviceRegistration registration;
        try {
            registration = DeviceRegistration.of(uid, deviceIds.getDeviceId(), token, role, appVersion);
        } catch (IllegalArgumentException invalid) {
            done(); // A token or version the rules would refuse: nothing to retry.
            return;
        }
        devices.register(registration, result -> {
            if (result.isSuccess() && uid.equals(auth.currentUid())) {
                store.markRegistered(uid, token, role, appVersion);
            }
            done();
        });
    }

    private void done() {
        busySince = IDLE;
        String waiting = pendingToken;
        pendingToken = null;
        if (waiting != null) {
            sync(waiting);
        }
    }

    /** The sign-out step that runs once, from whichever of the answer or the wait comes first. */
    private final class Exit {

        private final Runnable proceed;
        private boolean finished;
        @Nullable
        private DelayedExecutor.Cancellable timeout;

        Exit(Runnable proceed) {
            this.proceed = proceed;
        }

        void finish() {
            if (finished) {
                return;
            }
            finished = true;
            if (timeout != null) {
                timeout.cancel();
            }
            store.clear();
            busySince = IDLE;
            pendingToken = null;
            // A failed delete is not retried: the registration is already gone and the token is
            // useless to the worker once the account is signed out.
            tokens.delete(ignored -> { });
            proceed.run();
        }
    }
}
