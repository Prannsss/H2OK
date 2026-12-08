package com.h2ok.prannsss.app;

import android.os.StrictMode;

/**
 * Turns on StrictMode for debug builds so a phone running the debug app reports work that does not
 * belong on the main thread, and leaks, in logcat (tag {@code StrictMode}). It only logs: nothing
 * is killed and nothing is shown to the user. Release builds never call it.
 */
public final class DebugStrictMode {

    private DebugStrictMode() {
    }

    /** Starts logging disk reads and writes and network calls on the main thread, and leaks. */
    public static void enable() {
        StrictMode.setThreadPolicy(new StrictMode.ThreadPolicy.Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .penaltyLog()
                .build());
        StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder()
                .detectLeakedClosableObjects()
                .detectActivityLeaks()
                .penaltyLog()
                .build());
    }
}
