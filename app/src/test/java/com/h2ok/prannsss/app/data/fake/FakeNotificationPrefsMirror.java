package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.NotificationPrefsMirror;
import com.h2ok.prannsss.app.notifications.NotificationSettings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** In-memory {@link NotificationPrefsMirror}: keeps the last copy per user and counts the writes. */
public class FakeNotificationPrefsMirror implements NotificationPrefsMirror {

    private final Map<String, NotificationSettings> byUser = new HashMap<>();
    private final List<String> writeUids = new ArrayList<>();
    private AppError failure;

    /** Makes every write fail with the error; null clears it. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    @Override
    public void write(@NonNull String uid, @NonNull NotificationSettings settings,
            @NonNull Callback<Void> callback) {
        writeUids.add(uid);
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        byUser.put(uid, settings);
        callback.onResult(Result.success(null));
    }

    /** Returns the last copy saved for a user, or null. */
    @Nullable
    public NotificationSettings get(@NonNull String uid) {
        return byUser.get(uid);
    }

    /** Returns how many writes were attempted, failed ones included. */
    public int getWriteCount() {
        return writeUids.size();
    }
}
