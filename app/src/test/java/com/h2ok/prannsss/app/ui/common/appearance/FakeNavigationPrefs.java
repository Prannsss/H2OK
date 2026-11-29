package com.h2ok.prannsss.app.ui.common.appearance;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

/** In-memory {@link NavigationPrefs} for tests. */
public final class FakeNavigationPrefs implements NavigationPrefs {

    private final MutableLiveData<NavigationAppearance> appearance =
            new MutableLiveData<>(NavigationAppearance.DEFAULT);
    private int writeCount;

    @NonNull
    @Override
    public LiveData<NavigationAppearance> observe() {
        return appearance;
    }

    @Override
    public void setStyle(@NonNull NavigationStyle style) {
        writeCount++;
        appearance.setValue(appearance.getValue().withStyle(style));
    }

    @Override
    public void setShowLabels(boolean showLabels) {
        writeCount++;
        appearance.setValue(appearance.getValue().withShowLabels(showLabels));
    }

    /** How many times a setter was called. */
    public int getWriteCount() {
        return writeCount;
    }
}
