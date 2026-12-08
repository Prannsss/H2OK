package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.google.firebase.firestore.FirebaseFirestore;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.data.repo.NotificationPrefsMirror;
import com.h2ok.prannsss.app.notifications.NotificationSettings;

import java.util.Objects;

import javax.inject.Inject;

/**
 * Firestore-backed {@link NotificationPrefsMirror}: one update of the {@code notificationPrefs} field
 * of {@code users/{uid}}. The profile must exist (an update never creates it); the Security Rules let
 * the owner of the profile change this field with its exact shape.
 */
public final class FirestoreNotificationPrefsMirror implements NotificationPrefsMirror {

    private final FirebaseFirestore db;

    /**
     * Creates the mirror.
     *
     * @param db the Firestore instance
     */
    @Inject
    public FirestoreNotificationPrefsMirror(@NonNull FirebaseFirestore db) {
        this.db = Objects.requireNonNull(db, "db");
    }

    @Override
    public void write(@NonNull String uid, @NonNull NotificationSettings settings,
            @NonNull Callback<Void> callback) {
        Objects.requireNonNull(uid, "uid");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(callback, "callback");
        TaskResults.deliverVoid(db.collection(FirestorePaths.USERS).document(uid)
                .update(FirestorePaths.NOTIFICATION_PREFS, NotificationPrefsMapper.toMap(settings)), callback);
    }
}
