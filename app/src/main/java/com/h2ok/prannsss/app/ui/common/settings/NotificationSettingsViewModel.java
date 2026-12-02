package com.h2ok.prannsss.app.ui.common.settings;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.notifications.NotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationSettings;
import com.h2ok.prannsss.app.notifications.NotificationType;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/** State and actions of the Notifications screen: the master switch and one switch per kind. */
@HiltViewModel
public class NotificationSettingsViewModel extends ViewModel {

    private final NotificationPrefs prefs;

    /**
     * Creates the view model.
     *
     * @param prefs the notification switches
     */
    @Inject
    public NotificationSettingsViewModel(@NonNull NotificationPrefs prefs) {
        this.prefs = Objects.requireNonNull(prefs, "prefs");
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
        }
    }

    /** Turns one kind on or off; ignored when unchanged. */
    public void setTypeEnabled(@NonNull NotificationType type, boolean enabled) {
        Objects.requireNonNull(type, "type");
        if (prefs.getSettings().isTypeEnabled(type) != enabled) {
            prefs.setTypeEnabled(type, enabled);
        }
    }
}
