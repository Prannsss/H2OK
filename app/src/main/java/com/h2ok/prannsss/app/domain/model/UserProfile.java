package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.Nullable;

import java.time.Instant;
import java.util.Objects;

/** A signed-in user's profile as stored in {@code users/{uid}}. Immutable; create with {@link #builder()}. */
public final class UserProfile {

    private static final String UNKNOWN_INITIAL = "?";

    private final String uid;
    private final Role role;
    private final String fullName;
    private final PhoneNumber mobile;
    private final String email;
    private final boolean onboardingComplete;
    private final Instant privacyConsentAt;

    private UserProfile(Builder b) {
        this.uid = b.uid;
        this.role = b.role;
        this.fullName = b.fullName.trim();
        this.mobile = b.mobile;
        this.email = b.email;
        this.onboardingComplete = b.onboardingComplete;
        this.privacyConsentAt = b.privacyConsentAt;
    }

    /**
     * Starts a new builder. {@code uid}, {@code role} and {@code fullName} must be set before build.
     *
     * @return an empty builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns a builder pre-filled with this profile.
     *
     * @return a builder copy
     */
    public Builder toBuilder() {
        return new Builder()
                .uid(uid)
                .role(role)
                .fullName(fullName)
                .mobile(mobile)
                .email(email)
                .onboardingComplete(onboardingComplete)
                .privacyConsentAt(privacyConsentAt);
    }

    /**
     * Returns the Firebase user id.
     *
     * @return the uid
     */
    public String getUid() {
        return uid;
    }

    /**
     * Returns the role.
     *
     * @return {@link Role#BUYER} or {@link Role#OWNER}
     */
    public Role getRole() {
        return role;
    }

    /**
     * Returns the full name, trimmed.
     *
     * @return the name, may be empty before onboarding
     */
    public String getFullName() {
        return fullName;
    }

    /**
     * Returns the mobile number.
     *
     * @return the number, or null until it is given
     */
    @Nullable
    public PhoneNumber getMobile() {
        return mobile;
    }

    /**
     * Returns the Google email address.
     *
     * @return the email
     */
    public String getEmail() {
        return email;
    }

    /**
     * Tells whether the buyer has finished onboarding.
     *
     * @return true when onboarding is complete
     */
    public boolean isOnboardingComplete() {
        return onboardingComplete;
    }

    /**
     * Returns when the privacy notice was accepted.
     *
     * @return the consent time, or null if not accepted
     */
    @Nullable
    public Instant getPrivacyConsentAt() {
        return privacyConsentAt;
    }

    /**
     * Returns the first word of the full name.
     *
     * @return the first name, or an empty string if there is no name
     */
    public String firstName() {
        if (fullName.isEmpty()) {
            return "";
        }
        int space = fullName.indexOf(' ');
        return space < 0 ? fullName : fullName.substring(0, space);
    }

    /**
     * Returns the avatar letter: the first character of the name, upper case.
     *
     * @return the initial, or {@code "?"} when the name is blank
     */
    public String initial() {
        if (fullName.isEmpty()) {
            return UNKNOWN_INITIAL;
        }
        int codePoint = fullName.codePointAt(0);
        return new String(Character.toChars(Character.toUpperCase(codePoint)));
    }

    /**
     * Tells whether this user is the station owner.
     *
     * @return true for the owner role
     */
    public boolean isOwner() {
        return role == Role.OWNER;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof UserProfile)) {
            return false;
        }
        UserProfile other = (UserProfile) o;
        return onboardingComplete == other.onboardingComplete
                && uid.equals(other.uid)
                && role == other.role
                && fullName.equals(other.fullName)
                && Objects.equals(mobile, other.mobile)
                && email.equals(other.email)
                && Objects.equals(privacyConsentAt, other.privacyConsentAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uid, role, fullName, mobile, email, onboardingComplete, privacyConsentAt);
    }

    @Override
    public String toString() {
        return "UserProfile{uid=" + uid + ", role=" + role + ", onboardingComplete=" + onboardingComplete + "}";
    }

    /** Builder for {@link UserProfile}. */
    public static final class Builder {

        private String uid;
        private Role role;
        private String fullName = "";
        private PhoneNumber mobile;
        private String email = "";
        private boolean onboardingComplete;
        private Instant privacyConsentAt;

        private Builder() {
        }

        /**
         * Sets the Firebase user id.
         *
         * @param value the uid, required
         * @return this builder
         */
        public Builder uid(String value) {
            this.uid = Objects.requireNonNull(value, "uid");
            return this;
        }

        /**
         * Sets the role.
         *
         * @param value the role, required
         * @return this builder
         */
        public Builder role(Role value) {
            this.role = Objects.requireNonNull(value, "role");
            return this;
        }

        /**
         * Sets the full name.
         *
         * @param value the name, required (may be empty)
         * @return this builder
         */
        public Builder fullName(String value) {
            this.fullName = Objects.requireNonNull(value, "fullName");
            return this;
        }

        /**
         * Sets the mobile number.
         *
         * @param value the number, or null
         * @return this builder
         */
        public Builder mobile(@Nullable PhoneNumber value) {
            this.mobile = value;
            return this;
        }

        /**
         * Sets the email address.
         *
         * @param value the email, required (may be empty)
         * @return this builder
         */
        public Builder email(String value) {
            this.email = Objects.requireNonNull(value, "email");
            return this;
        }

        /**
         * Sets whether onboarding is complete.
         *
         * @param value true when complete
         * @return this builder
         */
        public Builder onboardingComplete(boolean value) {
            this.onboardingComplete = value;
            return this;
        }

        /**
         * Sets when the privacy notice was accepted.
         *
         * @param value the consent time, or null
         * @return this builder
         */
        public Builder privacyConsentAt(@Nullable Instant value) {
            this.privacyConsentAt = value;
            return this;
        }

        /**
         * Builds the profile.
         *
         * @return the immutable profile
         * @throws IllegalStateException if uid or role was not set
         */
        public UserProfile build() {
            if (uid == null) {
                throw new IllegalStateException("uid is required");
            }
            if (role == null) {
                throw new IllegalStateException("role is required");
            }
            return new UserProfile(this);
        }
    }
}
