package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.google.firebase.Timestamp;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Converts {@link UserProfile} to and from a {@code users/{uid}} document map. */
public final class UserProfileMapper {

    private UserProfileMapper() {
    }

    /**
     * Converts a profile to its stored fields (without createdAt and updatedAt).
     *
     * @param profile the profile
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull UserProfile profile) {
        Objects.requireNonNull(profile, "profile");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.ROLE, profile.getRole().wireValue());
        map.put(FirestorePaths.FULL_NAME, profile.getFullName());
        map.put(FirestorePaths.MOBILE,
                profile.getMobile() == null ? null : profile.getMobile().e164());
        map.put(FirestorePaths.EMAIL, profile.getEmail());
        map.put(FirestorePaths.ONBOARDING_COMPLETE, profile.isOnboardingComplete());
        Instant consent = profile.getPrivacyConsentAt();
        map.put(FirestorePaths.PRIVACY_CONSENT_AT,
                consent == null ? null : new Timestamp(consent.getEpochSecond(), consent.getNano()));
        return map;
    }

    /**
     * Rebuilds a profile from stored fields.
     *
     * @param uid the document id
     * @param data the document data
     * @return the profile
     * @throws IllegalArgumentException if a required field is missing or malformed
     */
    @NonNull
    public static UserProfile fromMap(@NonNull String uid, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(uid, "uid");
        Objects.requireNonNull(data, "data");
        String mobile = MapReader.optionalString(data, FirestorePaths.MOBILE);
        Object consent = data.get(FirestorePaths.PRIVACY_CONSENT_AT);
        Instant consentAt = null;
        if (consent instanceof Timestamp) {
            Timestamp ts = (Timestamp) consent;
            consentAt = Instant.ofEpochSecond(ts.getSeconds(), ts.getNanoseconds());
        }
        return UserProfile.builder()
                .uid(uid)
                .role(Role.fromWire(MapReader.requireString(data, FirestorePaths.ROLE)))
                .fullName(MapReader.string(data, FirestorePaths.FULL_NAME, ""))
                .mobile(mobile == null ? null : PhoneNumber.parse(mobile))
                .email(MapReader.string(data, FirestorePaths.EMAIL, ""))
                .onboardingComplete(MapReader.bool(data, FirestorePaths.ONBOARDING_COMPLETE, false))
                .privacyConsentAt(consentAt)
                .build();
    }
}
