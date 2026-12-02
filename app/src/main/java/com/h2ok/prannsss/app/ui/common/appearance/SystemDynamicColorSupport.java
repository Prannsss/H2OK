package com.h2ok.prannsss.app.ui.common.appearance;

import android.os.Build;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link DynamicColorSupport} read from the Android version. */
@Singleton
public final class SystemDynamicColorSupport implements DynamicColorSupport {

    /** Creates the check. */
    @Inject
    public SystemDynamicColorSupport() {
    }

    @Override
    public boolean isAvailable() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;
    }
}
