package com.h2ok.prannsss.app.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/**
 * What a profile card shows: the initial, the name and the email. The name or email may be missing
 * while the profile loads or when it could not be read.
 */
public final class ProfileSummary {

    private static final String UNKNOWN_INITIAL = "?";

    private final String initial;
    @Nullable private final String name;
    @Nullable private final String email;

    /**
     * Creates a summary.
     *
     * @param initial the avatar letter, not null
     * @param name the full name, or null when unknown
     * @param email the email, or null when unknown
     */
    public ProfileSummary(@NonNull String initial, @Nullable String name, @Nullable String email) {
        this.initial = Objects.requireNonNull(initial, "initial");
        this.name = name;
        this.email = email;
    }

    /**
     * Creates a summary with only an email, the way it looks before the profile is known.
     *
     * @param email the email from sign-in, or null when unknown
     * @return a summary with an unknown name
     */
    @NonNull
    public static ProfileSummary ofEmail(@Nullable String email) {
        return new ProfileSummary(UNKNOWN_INITIAL, null, email);
    }

    /** Returns the avatar letter. */
    @NonNull
    public String getInitial() {
        return initial;
    }

    /** Returns the full name, or null when unknown. */
    @Nullable
    public String getName() {
        return name;
    }

    /** Returns the email, or null when unknown. */
    @Nullable
    public String getEmail() {
        return email;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ProfileSummary)) {
            return false;
        }
        ProfileSummary other = (ProfileSummary) o;
        return initial.equals(other.initial) && Objects.equals(name, other.name)
                && Objects.equals(email, other.email);
    }

    @Override
    public int hashCode() {
        return Objects.hash(initial, name, email);
    }

    @NonNull
    @Override
    public String toString() {
        return "ProfileSummary{" + initial + ", name=" + name + ", email=" + email + '}';
    }
}
