package com.h2ok.prannsss.app.notifications;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link NotificationPrefs} backed by SharedPreferences, so the choices stay on this phone. */
@Singleton
public final class SharedPreferencesNotificationPrefs implements NotificationPrefs {

    private static final String PREFS_NAME = "h2ok_notification_switches";
    private static final String KEY_MASTER = "master_enabled";
    private static final String KEY_TYPE_PREFIX = "type_enabled_";
    private static final String KEY_EMAIL_PREFIX = "email_enabled_";
    private static final boolean DEFAULT_ENABLED = true;

    private final SharedPreferences preferences;
    private final MutableLiveData<NotificationSettings> settings = new MutableLiveData<>();

    /**
     * Creates the store and loads the saved choices.
     *
     * @param context the application context, required
     */
    @Inject
    public SharedPreferencesNotificationPrefs(@NonNull @ApplicationContext Context context) {
        Objects.requireNonNull(context, "context");
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        settings.setValue(load());
    }

    @NonNull
    @Override
    public NotificationSettings getSettings() {
        return load();
    }

    @Override
    public void setMasterEnabled(boolean enabled) {
        preferences.edit().putBoolean(KEY_MASTER, enabled).apply();
        publish();
    }

    @Override
    public void setTypeEnabled(@NonNull NotificationType type, boolean enabled) {
        Objects.requireNonNull(type, "type");
        preferences.edit().putBoolean(KEY_TYPE_PREFIX + type.name(), enabled).apply();
        publish();
    }

    @Override
    public void setEmailEnabled(@NonNull EmailType type, boolean enabled) {
        Objects.requireNonNull(type, "type");
        preferences.edit().putBoolean(KEY_EMAIL_PREFIX + type.name(), enabled).apply();
        publish();
    }

    @NonNull
    @Override
    public LiveData<NotificationSettings> observe() {
        return settings;
    }

    private NotificationSettings load() {
        Set<NotificationType> on = EnumSet.noneOf(NotificationType.class);
        for (NotificationType type : NotificationType.values()) {
            if (preferences.getBoolean(KEY_TYPE_PREFIX + type.name(), DEFAULT_ENABLED)) {
                on.add(type);
            }
        }
        Set<EmailType> emails = EnumSet.noneOf(EmailType.class);
        for (EmailType type : EmailType.values()) {
            if (preferences.getBoolean(KEY_EMAIL_PREFIX + type.name(), DEFAULT_ENABLED)) {
                emails.add(type);
            }
        }
        return new NotificationSettings(preferences.getBoolean(KEY_MASTER, DEFAULT_ENABLED), on,
                new EmailPrefs(emails));
    }

    private void publish() {
        NotificationSettings current = load();
        if (Looper.myLooper() == Looper.getMainLooper()) {
            settings.setValue(current);
        } else {
            settings.postValue(current);
        }
    }
}
