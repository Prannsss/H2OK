package com.h2ok.prannsss.app.notifications.push;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import dagger.Lazy;
import dagger.hilt.android.AndroidEntryPoint;

import javax.inject.Inject;

/**
 * Receives Firebase Cloud Messaging events. Data-only messages from the push worker become
 * notifications through {@link PushHandler}; a new token is saved through {@link PushTokenSync}.
 *
 * <p>{@link #onMessageReceived} runs on a background thread and only reads thread-safe state; the token
 * sync touches LiveData and so is moved to the main thread.
 */
@AndroidEntryPoint
public class H2OkMessagingService extends FirebaseMessagingService {

    @Inject
    PushHandler handler;

    @Inject
    Lazy<PushTokenSync> tokenSync;

    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        handler.handle(message.getData());
    }

    @Override
    public void onNewToken(@NonNull String token) {
        new Handler(Looper.getMainLooper()).post(() -> tokenSync.get().onNewToken(token));
    }
}
