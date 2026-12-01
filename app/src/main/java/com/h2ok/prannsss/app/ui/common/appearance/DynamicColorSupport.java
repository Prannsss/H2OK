package com.h2ok.prannsss.app.ui.common.appearance;

/** Tells whether this phone can use wallpaper colors (Android 12 and later). Injectable for tests. */
@FunctionalInterface
public interface DynamicColorSupport {

    /**
     * Checks the phone.
     *
     * @return true on Android 12 (API 31) and later
     */
    boolean isAvailable();
}
