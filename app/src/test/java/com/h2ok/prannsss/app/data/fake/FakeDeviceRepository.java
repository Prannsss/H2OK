package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.DeviceRepository;
import com.h2ok.prannsss.app.domain.model.DeviceRegistration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory {@link DeviceRepository}: keeps registrations by "uid/deviceId" and records every call.
 * Callbacks run synchronously. {@link #unregister} uses the uid set with {@link #setSignedInUid}.
 */
public class FakeDeviceRepository implements DeviceRepository {

    private final Map<String, DeviceRegistration> stored = new LinkedHashMap<>();
    private final List<DeviceRegistration> registerCalls = new ArrayList<>();
    private final List<String> unregisterCalls = new ArrayList<>();
    private String signedInUid;
    private AppError failure;

    /** Sets the user that {@link #unregister} acts for; null means nobody is signed in. */
    public void setSignedInUid(@Nullable String uid) {
        this.signedInUid = uid;
    }

    /** Makes every call fail with the error; null clears it. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    @Override
    public void register(@NonNull DeviceRegistration registration, @NonNull Callback<Void> callback) {
        registerCalls.add(registration);
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        stored.put(registration.getUid() + "/" + registration.getDeviceId(), registration);
        callback.onResult(Result.success(null));
    }

    @Override
    public void unregister(@NonNull String deviceId, @NonNull Callback<Void> callback) {
        unregisterCalls.add(deviceId);
        if (signedInUid == null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_SIGNED_IN, "Not signed in")));
            return;
        }
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        stored.remove(signedInUid + "/" + deviceId);
        callback.onResult(Result.success(null));
    }

    /** Returns the saved registration of a user's device, or null. */
    @Nullable
    public DeviceRegistration get(@NonNull String uid, @NonNull String deviceId) {
        return stored.get(uid + "/" + deviceId);
    }

    /** Returns how many registrations are saved. */
    public int size() {
        return stored.size();
    }

    /** Returns every register call, including failed ones, in order. */
    @NonNull
    public List<DeviceRegistration> getRegisterCalls() {
        return List.copyOf(registerCalls);
    }

    /** Returns the device id of every unregister call, in order. */
    @NonNull
    public List<String> getUnregisterCalls() {
        return List.copyOf(unregisterCalls);
    }
}
