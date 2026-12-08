package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.core.Callback;

/** Where the push token comes from (Firebase Cloud Messaging), behind an interface so it can be faked. */
public interface PushTokenSource {

    /**
     * Fetches the current push token.
     *
     * @param callback receives the token or an error, on the main thread
     */
    void fetch(@NonNull Callback<String> callback);

    /**
     * Deletes the local token, so no push arrives for the account that just signed out.
     *
     * @param callback receives success or an error, on the main thread
     */
    void delete(@NonNull Callback<Void> callback);
}
