package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.data.repo.DeviceIdProvider;

/** {@link DeviceIdProvider} with a fixed id for tests. */
public class FakeDeviceIdProvider implements DeviceIdProvider {

    private final String id;

    /** Creates the provider with the id {@code device-1}. */
    public FakeDeviceIdProvider() {
        this("device-1");
    }

    /**
     * Creates the provider with the given id.
     *
     * @param id the id every call returns
     */
    public FakeDeviceIdProvider(@NonNull String id) {
        this.id = id;
    }

    @NonNull
    @Override
    public String getDeviceId() {
        return id;
    }
}
