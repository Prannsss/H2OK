package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.domain.model.Role;

/** Finds the role of a signed-in user. */
public interface PushRoleSource {

    /**
     * Looks up the role.
     *
     * @param uid the user, required
     * @param callback receives the role or an error, once, on the main thread
     */
    void resolve(@NonNull String uid, @NonNull Callback<Role> callback);
}
