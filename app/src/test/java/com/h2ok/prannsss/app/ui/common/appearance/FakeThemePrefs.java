package com.h2ok.prannsss.app.ui.common.appearance;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

/** In-memory {@link ThemePrefs} for tests. */
public final class FakeThemePrefs implements ThemePrefs {

    private final MutableLiveData<ThemeSettings> settings = new MutableLiveData<>(ThemeSettings.DEFAULT);
    private int writeCount;

    @NonNull
    @Override
    public LiveData<ThemeSettings> observe() {
        return settings;
    }

    @NonNull
    @Override
    public ThemeSettings get() {
        return settings.getValue();
    }

    @Override
    public void setMode(@NonNull ThemeMode mode) {
        writeCount++;
        settings.setValue(get().withMode(mode));
    }

    @Override
    public void setDynamicColor(boolean enabled) {
        writeCount++;
        settings.setValue(get().withDynamicColor(enabled));
    }

    /** How many times a setter was called. */
    public int getWriteCount() {
        return writeCount;
    }
}
