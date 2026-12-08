package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessaging;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * {@link PushTokenSource} over Firebase Cloud Messaging. Firebase is only touched when a method is
 * called, never when the object is created, so the object is cheap to inject.
 */
@Singleton
public final class FirebasePushTokenSource implements PushTokenSource {

    /** Creates the source. */
    @Inject
    public FirebasePushTokenSource() {
        // Nothing to set up: FirebaseMessaging.getInstance() is called on use.
    }

    @Override
    public void fetch(@NonNull Callback<String> callback) {
        Objects.requireNonNull(callback, "callback");
        FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
            String token = task.isSuccessful() ? task.getResult() : null;
            if (token == null || token.isBlank()) {
                callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN,
                        "The push token is not available yet")));
            } else {
                callback.onResult(Result.success(token));
            }
        });
    }

    @Override
    public void delete(@NonNull Callback<Void> callback) {
        Objects.requireNonNull(callback, "callback");
        FirebaseMessaging.getInstance().deleteToken().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                callback.onResult(Result.success(null));
            } else {
                callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN,
                        "The push token could not be deleted")));
            }
        });
    }
}
