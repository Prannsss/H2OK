package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

/** In-memory {@link NotificationPrefs} for tests; every switch starts on. */
public final class FakeNotificationPrefs implements NotificationPrefs {

    private final MutableLiveData<NotificationSettings> settings =
            new MutableLiveData<>(NotificationSettings.allOn());

    @NonNull
    @Override
    public NotificationSettings getSettings() {
        return settings.getValue();
    }

    @Override
    public void setMasterEnabled(boolean enabled) {
        settings.setValue(getSettings().withMaster(enabled));
    }

    @Override
    public void setTypeEnabled(@NonNull NotificationType type, boolean enabled) {
        settings.setValue(getSettings().withType(type, enabled));
    }

    @Override
    public void setEmailEnabled(@NonNull EmailType type, boolean enabled) {
        settings.setValue(getSettings().withEmail(type, enabled));
    }

    @NonNull
    @Override
    public LiveData<NotificationSettings> observe() {
        return settings;
    }
}
