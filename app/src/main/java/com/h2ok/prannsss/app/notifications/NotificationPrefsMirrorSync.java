package com.h2ok.prannsss.app.notifications;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.NotificationPrefsMirror;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Copies the in-app notification switches to the signed-in user's profile
 * ({@code users/{uid}.notificationPrefs}) so the push worker respects them: when a switch changes,
 * and once after sign-in. {@link #refresh} is cheap and safe to call often (every app screen start): it
 * writes only when the signed-in user or the switches differ from the last copy that was saved, and a
 * failed write (offline, profile not created yet) is simply tried again on the next call.
 */
@Singleton
public final class NotificationPrefsMirrorSync {

    private final NotificationPrefs prefs;
    private final AuthRepository auth;
    private final NotificationPrefsMirror mirror;

    private boolean started;
    private boolean writing;
    @Nullable
    private String savedUid;
    @Nullable
    private NotificationSettings saved;

    private final Observer<NotificationSettings> observer = settings -> refresh();

    /**
     * Creates the sync; nothing happens until {@link #start}.
     *
     * @param prefs the notification switches
     * @param auth tells who is signed in
     * @param mirror writes the copy
     */
    @Inject
    public NotificationPrefsMirrorSync(@NonNull NotificationPrefs prefs, @NonNull AuthRepository auth,
            @NonNull NotificationPrefsMirror mirror) {
        this.prefs = Objects.requireNonNull(prefs, "prefs");
        this.auth = Objects.requireNonNull(auth, "auth");
        this.mirror = Objects.requireNonNull(mirror, "mirror");
    }

    /** Starts following the switches and copies them now when someone is signed in. Safe to repeat. */
    @MainThread
    public void start() {
        if (started) {
            refresh();
            return;
        }
        started = true;
        prefs.observe().observeForever(observer);
    }

    /**
     * Writes the switches to the profile when the signed-in user or the switches differ from the last
     * saved copy. Does nothing when nobody is signed in or a write is already on its way.
     */
    @MainThread
    public void refresh() {
        String uid = auth.currentUid();
        if (uid == null || writing) {
            return;
        }
        NotificationSettings current = prefs.getSettings();
        if (uid.equals(savedUid) && current.equals(saved)) {
            return;
        }
        writing = true;
        mirror.write(uid, current, result -> {
            writing = false;
            if (result.isSuccess()) {
                savedUid = uid;
                saved = current;
                // A switch may have changed while this write was on its way.
                if (!prefs.getSettings().equals(current)) {
                    refresh();
                }
            }
        });
    }
}
