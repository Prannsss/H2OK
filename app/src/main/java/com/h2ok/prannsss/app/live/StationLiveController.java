package com.h2ok.prannsss.app.live;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.live.StationLiveGate;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Decides when the owner's "Station is live" service runs. {@link #refresh} is called whenever one of
 * the app's screens starts (and once a minute by the running service): the service is started while
 * the app is on screen during opening hours, and stopped on sign-out, for a signed-in buyer, when the
 * owner switched it off, pressed "Stop for today", or the station has closed.
 *
 * <p>The service is only ever started from an on-screen app; a worker cannot start it (Android 12+).
 */
@Singleton
public final class StationLiveController implements StationLiveSwitch {

    private final AuthRepository auth;
    private final UserRepository users;
    private final StationRepository station;
    private final StationLivePrefs prefs;
    private final LiveServiceLauncher launcher;
    private final Clock clock;

    @Nullable
    private String activeUid;
    @Nullable
    private Role role;
    @Nullable
    private StationSettings settings;
    @Nullable
    private LiveData<Result<UserProfile>> profileSource;
    @Nullable
    private LiveData<Result<StationSettings>> settingsSource;

    private final Observer<Result<UserProfile>> profileObserver = this::onProfile;
    private final Observer<Result<StationSettings>> settingsObserver = this::onSettings;

    /**
     * Creates the controller; nothing is observed until {@link #refresh}.
     *
     * @param auth tells who is signed in
     * @param users supplies the role
     * @param station supplies the opening hours
     * @param prefs the owner's choices
     * @param launcher starts and stops the service
     * @param clock the current time
     */
    @Inject
    public StationLiveController(@NonNull AuthRepository auth, @NonNull UserRepository users,
            @NonNull StationRepository station, @NonNull StationLivePrefs prefs,
            @NonNull LiveServiceLauncher launcher, @NonNull Clock clock) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.users = Objects.requireNonNull(users, "users");
        this.station = Objects.requireNonNull(station, "station");
        this.prefs = Objects.requireNonNull(prefs, "prefs");
        this.launcher = Objects.requireNonNull(launcher, "launcher");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Starts or stops the service to match who is signed in, the owner's choices and the opening
     * hours. Cheap and safe to call often, on the main thread.
     */
    @MainThread
    public void refresh() {
        String uid = auth.currentUid();
        if (uid == null) {
            detach();
            launcher.stop();
            return;
        }
        if (!uid.equals(activeUid)) {
            detach();
            activeUid = uid;
            profileSource = users.observeProfile(uid);
            profileSource.observeForever(profileObserver);
            settingsSource = station.observeSettings();
            settingsSource.observeForever(settingsObserver);
        }
        evaluate();
    }

    /**
     * Stops the service for the rest of today: the day is remembered, so it does not start again until
     * tomorrow's opening. Used by the "Stop for today" action and by swiping the notification away.
     */
    @MainThread
    public void stopForToday() {
        prefs.setStoppedFor(today());
        launcher.stop();
    }

    @NonNull
    @Override
    public LiveData<Boolean> observeEnabled() {
        return prefs.observeEnabled();
    }

    @MainThread
    @Override
    public void setEnabled(boolean enabled) {
        prefs.setEnabled(enabled);
        if (enabled) {
            evaluate();
        } else {
            launcher.stop();
        }
    }

    private void onProfile(Result<UserProfile> result) {
        if (activeUid == null || !result.isSuccess() || result.getValue() == null) {
            return;
        }
        role = result.getValue().getRole();
        evaluate();
    }

    private void onSettings(Result<StationSettings> result) {
        if (activeUid == null || !result.isSuccess() || result.getValue() == null) {
            return;
        }
        settings = result.getValue();
        evaluate();
    }

    private void evaluate() {
        if (activeUid == null) {
            return;
        }
        if (role != null && role != Role.OWNER) {
            launcher.stop();
            return;
        }
        if (role == null || settings == null) {
            return;
        }
        boolean run = StationLiveGate.shouldRun(settings, prefs.isEnabled(), prefs.getStoppedFor(),
                LocalDateTime.now(clock.withZone(StationLiveGate.ZONE)));
        if (run) {
            launcher.start();
        } else {
            launcher.stop();
        }
    }

    private void detach() {
        if (profileSource != null) {
            profileSource.removeObserver(profileObserver);
            profileSource = null;
        }
        if (settingsSource != null) {
            settingsSource.removeObserver(settingsObserver);
            settingsSource = null;
        }
        activeUid = null;
        role = null;
        settings = null;
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(StationLiveGate.ZONE));
    }
}
