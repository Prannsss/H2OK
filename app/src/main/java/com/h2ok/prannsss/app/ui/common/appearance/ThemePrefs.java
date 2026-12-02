package com.h2ok.prannsss.app.ui.common.appearance;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

/** Device-local storage of the theme choices. */
public interface ThemePrefs {

    /** The current settings; emits again whenever they change. Never null. */
    @NonNull
    LiveData<ThemeSettings> observe();

    /** The current settings, read without observing. */
    @NonNull
    ThemeSettings get();

    /** Saves the light/dark choice. */
    void setMode(@NonNull ThemeMode mode);

    /** Saves whether Dynamic color is on. */
    void setDynamicColor(boolean enabled);
}
