package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.notifications.EmailPrefs;
import com.h2ok.prannsss.app.notifications.EmailType;
import com.h2ok.prannsss.app.notifications.NotificationSettings;
import com.h2ok.prannsss.app.notifications.NotificationType;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Converts {@link NotificationSettings} to and from the {@code users/{uid}.notificationPrefs} map:
 * {@code {master: bool, types: {NEW_ORDERS, LOW_STOCK, MAINTENANCE, ORDER_UPDATES, DELIVERY_REMINDERS:
 * bool}, email: {ON_THE_WAY, DELIVERED: bool}}}. Writing always includes every key (the Security
 * Rules want the exact shape); reading treats anything missing as on, as the push worker does.
 */
public final class NotificationPrefsMapper {

    private NotificationPrefsMapper() {
    }

    /**
     * Converts the switches to the stored map.
     *
     * @param settings the switches, required
     * @return a mutable map with every key
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull NotificationSettings settings) {
        Objects.requireNonNull(settings, "settings");
        Map<String, Object> types = new HashMap<>();
        for (NotificationType type : NotificationType.values()) {
            types.put(type.name(), settings.isTypeEnabled(type));
        }
        Map<String, Object> email = new HashMap<>();
        for (EmailType type : EmailType.values()) {
            email.put(type.name(), settings.isEmailEnabled(type));
        }
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.PREFS_MASTER, settings.isMasterEnabled());
        map.put(FirestorePaths.PREFS_TYPES, types);
        map.put(FirestorePaths.PREFS_EMAIL, email);
        return map;
    }

    /**
     * Rebuilds the switches from a stored map. A missing map, key or a value that is not a boolean
     * means on.
     *
     * @param data the stored {@code notificationPrefs} value, may be null
     * @return the switches
     */
    @NonNull
    public static NotificationSettings fromMap(@Nullable Object data) {
        if (!(data instanceof Map)) {
            return NotificationSettings.allOn();
        }
        Map<?, ?> map = (Map<?, ?>) data;
        Map<?, ?> types = subMap(map.get(FirestorePaths.PREFS_TYPES));
        Map<?, ?> email = subMap(map.get(FirestorePaths.PREFS_EMAIL));
        Set<NotificationType> on = EnumSet.noneOf(NotificationType.class);
        for (NotificationType type : NotificationType.values()) {
            if (flag(types.get(type.name()))) {
                on.add(type);
            }
        }
        Set<EmailType> emails = EnumSet.noneOf(EmailType.class);
        for (EmailType type : EmailType.values()) {
            if (flag(email.get(type.name()))) {
                emails.add(type);
            }
        }
        return new NotificationSettings(flag(map.get(FirestorePaths.PREFS_MASTER)), on, new EmailPrefs(emails));
    }

    private static Map<?, ?> subMap(Object value) {
        return value instanceof Map ? (Map<?, ?>) value : new HashMap<>();
    }

    private static boolean flag(Object value) {
        return !(value instanceof Boolean) || (Boolean) value;
    }
}
