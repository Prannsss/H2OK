package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * The notification switches: one master switch, one per {@link NotificationType} and one per
 * {@link EmailType} (Stage 8d). Immutable. The same values are mirrored to the user's profile so the push
 * worker respects them.
 */
public final class NotificationSettings {

    private final boolean master;
    private final Set<NotificationType> enabledTypes;
    private final EmailPrefs email;

    /**
     * Creates the settings with every email on.
     *
     * @param master whether notifications are on at all
     * @param enabledTypes the kinds switched on, required; copied
     */
    public NotificationSettings(boolean master, @NonNull Set<NotificationType> enabledTypes) {
        this(master, enabledTypes, EmailPrefs.allOn());
    }

    /**
     * Creates the settings.
     *
     * @param master whether notifications are on at all
     * @param enabledTypes the kinds switched on, required; copied
     * @param email the email switches, required
     */
    public NotificationSettings(boolean master, @NonNull Set<NotificationType> enabledTypes,
            @NonNull EmailPrefs email) {
        this.master = master;
        this.email = Objects.requireNonNull(email, "email");
        Objects.requireNonNull(enabledTypes, "enabledTypes");
        Set<NotificationType> copy = EnumSet.noneOf(NotificationType.class);
        copy.addAll(enabledTypes);
        this.enabledTypes = copy;
    }

    /**
     * Returns the starting point: everything on.
     *
     * @return the default settings
     */
    @NonNull
    public static NotificationSettings allOn() {
        return new NotificationSettings(true, EnumSet.allOf(NotificationType.class));
    }

    /**
     * Tells whether the master switch is on.
     *
     * @return true when notifications are on at all
     */
    public boolean isMasterEnabled() {
        return master;
    }

    /**
     * Tells whether a kind's own switch is on, whatever the master says.
     *
     * @param type the kind, required
     * @return true when its switch is on
     */
    public boolean isTypeEnabled(@NonNull NotificationType type) {
        return enabledTypes.contains(Objects.requireNonNull(type, "type"));
    }

    /**
     * Tells whether a kind may be posted and scheduled: the master and the kind are both on.
     *
     * @param type the kind, required
     * @return true when it is allowed
     */
    public boolean isAllowed(@NonNull NotificationType type) {
        return master && isTypeEnabled(type);
    }

    /**
     * Returns a copy with the master switch changed.
     *
     * @param value the new master state
     * @return the new settings
     */
    @NonNull
    public NotificationSettings withMaster(boolean value) {
        return new NotificationSettings(value, enabledTypes, email);
    }

    /**
     * Returns a copy with one kind switched on or off.
     *
     * @param type the kind, required
     * @param value the new state
     * @return the new settings
     */
    @NonNull
    public NotificationSettings withType(@NonNull NotificationType type, boolean value) {
        Objects.requireNonNull(type, "type");
        Set<NotificationType> next = EnumSet.noneOf(NotificationType.class);
        next.addAll(enabledTypes);
        if (value) {
            next.add(type);
        } else {
            next.remove(type);
        }
        return new NotificationSettings(master, next, email);
    }

    /**
     * Returns the email switches.
     *
     * @return the email switches
     */
    @NonNull
    public EmailPrefs getEmail() {
        return email;
    }

    /**
     * Tells whether one email is switched on. Emails do not depend on the master switch.
     *
     * @param type the email, required
     * @return true when it is on
     */
    public boolean isEmailEnabled(@NonNull EmailType type) {
        return email.isEnabled(type);
    }

    /**
     * Returns a copy with one email switched on or off.
     *
     * @param type the email, required
     * @param value the new state
     * @return the new settings
     */
    @NonNull
    public NotificationSettings withEmail(@NonNull EmailType type, boolean value) {
        return new NotificationSettings(master, enabledTypes, email.with(type, value));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof NotificationSettings)) {
            return false;
        }
        NotificationSettings other = (NotificationSettings) o;
        return master == other.master && enabledTypes.equals(other.enabledTypes)
                && email.equals(other.email);
    }

    @Override
    public int hashCode() {
        return Objects.hash(master, enabledTypes, email);
    }

    @NonNull
    @Override
    public String toString() {
        return "NotificationSettings{master=" + master + ", types=" + enabledTypes + ", " + email + '}';
    }
}
