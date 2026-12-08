package com.h2ok.prannsss.app.live;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.time.LocalDate;

/** In-memory {@link StationLivePrefs} for tests; the switch starts on. */
public final class FakeStationLivePrefs implements StationLivePrefs {

    private final MutableLiveData<Boolean> enabled = new MutableLiveData<>(Boolean.TRUE);
    private LocalDate stoppedFor;

    @Override
    public boolean isEnabled() {
        return Boolean.TRUE.equals(enabled.getValue());
    }

    @Override
    public void setEnabled(boolean value) {
        enabled.setValue(value);
    }

    @NonNull
    @Override
    public LiveData<Boolean> observeEnabled() {
        return enabled;
    }

    @Nullable
    @Override
    public LocalDate getStoppedFor() {
        return stoppedFor;
    }

    @Override
    public void setStoppedFor(@NonNull LocalDate day) {
        stoppedFor = day;
    }
}
