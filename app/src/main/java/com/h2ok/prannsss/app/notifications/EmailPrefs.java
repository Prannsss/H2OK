package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/** The email switches, one per {@link EmailType}, all on by default. Immutable. */
public final class EmailPrefs {

    private final Set<EmailType> enabled;

    /**
     * Creates the switches.
     *
     * @param enabled the emails switched on, required; copied
     */
    public EmailPrefs(@NonNull Set<EmailType> enabled) {
        Objects.requireNonNull(enabled, "enabled");
        Set<EmailType> copy = EnumSet.noneOf(EmailType.class);
        copy.addAll(enabled);
        this.enabled = copy;
    }

    /**
     * Returns the starting point: every email on.
     *
     * @return the default switches
     */
    @NonNull
    public static EmailPrefs allOn() {
        return new EmailPrefs(EnumSet.allOf(EmailType.class));
    }

    /**
     * Tells whether an email is switched on.
     *
     * @param type the email, required
     * @return true when it is on
     */
    public boolean isEnabled(@NonNull EmailType type) {
        return enabled.contains(Objects.requireNonNull(type, "type"));
    }

    /**
     * Returns a copy with one email switched on or off.
     *
     * @param type the email, required
     * @param value the new state
     * @return the new switches
     */
    @NonNull
    public EmailPrefs with(@NonNull EmailType type, boolean value) {
        Objects.requireNonNull(type, "type");
        Set<EmailType> next = EnumSet.noneOf(EmailType.class);
        next.addAll(enabled);
        if (value) {
            next.add(type);
        } else {
            next.remove(type);
        }
        return new EmailPrefs(next);
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof EmailPrefs && enabled.equals(((EmailPrefs) o).enabled));
    }

    @Override
    public int hashCode() {
        return enabled.hashCode();
    }

    @NonNull
    @Override
    public String toString() {
        return "EmailPrefs{" + enabled + '}';
    }
}
