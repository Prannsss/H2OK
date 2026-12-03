package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/** The notification switches: one master switch and one per {@link NotificationType}. Immutable. */
public final class NotificationSettings {

    private final boolean master;
    private final Set<NotificationType> enabledTypes;

    /**
     * Creates the settings.
     *
     * @param master whether notifications are on at all
     * @param enabledTypes the kinds switched on, required; copied
     */
    public NotificationSettings(boolean master, @NonNull Set<NotificationType> enabledTypes) {
        this.master = master;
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
        return new NotificationSettings(value, enabledTypes);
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
        return new NotificationSettings(master, next);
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
        return master == other.master && enabledTypes.equals(other.enabledTypes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(master, enabledTypes);
    }

    @NonNull
    @Override
    public String toString() {
        return "NotificationSettings{master=" + master + ", types=" + enabledTypes + '}';
    }
}
