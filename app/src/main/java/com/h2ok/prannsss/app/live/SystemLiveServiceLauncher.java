package com.h2ok.prannsss.app.live;

import android.content.Context;
import android.content.Intent;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ProcessLifecycleOwner;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * {@link LiveServiceLauncher} for the real phone. A foreground service of type specialUse cannot be
 * started from the background on Android 12 and later, and a worker is not exempt, so a start is only
 * attempted while the app is on screen; if the system still refuses, the refusal is logged and the
 * owner relies on push.
 */
@Singleton
public final class SystemLiveServiceLauncher implements LiveServiceLauncher {

    private static final String TAG = "StationLive";

    private final Context context;
    private final StationLiveRunState runState;

    /**
     * Creates the launcher.
     *
     * @param context the application context, required
     * @param runState tells whether the service already runs, required
     */
    @Inject
    public SystemLiveServiceLauncher(@NonNull @ApplicationContext Context context,
            @NonNull StationLiveRunState runState) {
        this.context = Objects.requireNonNull(context, "context");
        this.runState = Objects.requireNonNull(runState, "runState");
    }

    @Override
    public boolean start() {
        if (runState.isRunning()) {
            return true;
        }
        if (!ProcessLifecycleOwner.get().getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
            return false;
        }
        try {
            ContextCompat.startForegroundService(context, new Intent(context, StationLiveService.class));
            return true;
        } catch (IllegalStateException | SecurityException e) {
            // ForegroundServiceStartNotAllowedException is an IllegalStateException (Android 12+).
            Log.w(TAG, "The system did not allow the live service to start; push covers the owner", e);
            return false;
        }
    }

    @Override
    public void stop() {
        context.stopService(new Intent(context, StationLiveService.class));
    }
}
