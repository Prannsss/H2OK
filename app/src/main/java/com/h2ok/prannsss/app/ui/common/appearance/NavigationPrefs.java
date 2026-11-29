package com.h2ok.prannsss.app.ui.common.appearance;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

/** Device-local storage of the bottom navigation appearance. */
public interface NavigationPrefs {

    /** The current appearance; emits again whenever it changes. Never null. */
    @NonNull
    LiveData<NavigationAppearance> observe();

    /** Saves the bar style. */
    void setStyle(@NonNull NavigationStyle style);

    /** Saves whether item names are shown. */
    void setShowLabels(boolean showLabels);
}
