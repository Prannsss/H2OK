package com.h2ok.prannsss.app.ui.common.settings;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.live.StationLiveSwitch;
import com.h2ok.prannsss.app.notifications.EmailType;
import com.h2ok.prannsss.app.notifications.NotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationPrefsMirrorSync;
import com.h2ok.prannsss.app.notifications.NotificationSettings;
import com.h2ok.prannsss.app.notifications.NotificationType;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/**
 * State and actions of the Notifications screen: the master switch, one switch per kind, one per email
 * and the owner's "Keep station live while open" switch. Every change is copied to the profile mirror so
 * the push worker respects it.
 */
@HiltViewModel
public class NotificationSettingsViewModel extends ViewModel {

    private final NotificationPrefs prefs;
    private final Runnable refreshMirror;
    private final StationLiveSwitch live;

    /**
     * Creates the view model.
     *
     * @param prefs the notification switches
     * @param mirror copies the switches to the profile after each change
     * @param live the owner's live-service switch
     */
    @Inject
    public NotificationSettingsViewModel(@NonNull NotificationPrefs prefs,
            @NonNull NotificationPrefsMirrorSync mirror, @NonNull StationLiveSwitch live) {
        this(prefs, Objects.requireNonNull(mirror, "mirror")::refresh, live);
    }

    /**
     * Creates the view model with an explicit mirror step.
     *
     * @param prefs the notification switches
     * @param refreshMirror runs after every switch change
     * @param live the owner's live-service switch
     */
    public NotificationSettingsViewModel(@NonNull NotificationPrefs prefs, @NonNull Runnable refreshMirror,
            @NonNull StationLiveSwitch live) {
        this.prefs = Objects.requireNonNull(prefs, "prefs");
        this.refreshMirror = Objects.requireNonNull(refreshMirror, "refreshMirror");
        this.live = Objects.requireNonNull(live, "live");
    }

    /**
     * Creates the view model for the switches alone: no profile mirror, and a live switch that only
     * remembers its state in memory.
     *
     * @param prefs the notification switches
     */
    public NotificationSettingsViewModel(@NonNull NotificationPrefs prefs) {
        this(prefs, () -> { }, new MemoryLiveSwitch());
    }

    /** The switches as they are now. */
    @NonNull
    public LiveData<NotificationSettings> getSettings() {
        return prefs.observe();
    }

    /** Turns every notification on or off; the per-kind switches keep their state. */
    public void setMasterEnabled(boolean enabled) {
        if (prefs.getSettings().isMasterEnabled() != enabled) {
            prefs.setMasterEnabled(enabled);
            refreshMirror.run();
        }
    }

    /** Turns one kind on or off; ignored when unchanged. */
    public void setTypeEnabled(@NonNull NotificationType type, boolean enabled) {
        Objects.requireNonNull(type, "type");
        if (prefs.getSettings().isTypeEnabled(type) != enabled) {
            prefs.setTypeEnabled(type, enabled);
            refreshMirror.run();
        }
    }

    /** Turns one email on or off; ignored when unchanged. Emails do not depend on the master switch. */
    public void setEmailEnabled(@NonNull EmailType type, boolean enabled) {
        Objects.requireNonNull(type, "type");
        if (prefs.getSettings().isEmailEnabled(type) != enabled) {
            prefs.setEmailEnabled(type, enabled);
            refreshMirror.run();
        }
    }

    /** The owner's "Keep station live while open" switch. */
    @NonNull
    public LiveData<Boolean> getLiveEnabled() {
        return live.observeEnabled();
    }

    /** Turns the owner's live service on or off; off stops it at once. */
    public void setLiveEnabled(boolean enabled) {
        live.setEnabled(enabled);
    }

    /** A live switch that only remembers its state, on by default. */
    private static final class MemoryLiveSwitch implements StationLiveSwitch {

        private final MutableLiveData<Boolean> enabled = new MutableLiveData<>(Boolean.TRUE);

        @NonNull
        @Override
        public LiveData<Boolean> observeEnabled() {
            return enabled;
        }

        @Override
        public void setEnabled(boolean value) {
            enabled.setValue(value);
        }
    }
}
