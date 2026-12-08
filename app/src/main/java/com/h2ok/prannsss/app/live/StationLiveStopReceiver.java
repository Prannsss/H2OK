package com.h2ok.prannsss.app.live;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;

import dagger.hilt.EntryPoint;
import dagger.hilt.InstallIn;
import dagger.hilt.android.EntryPointAccessors;
import dagger.hilt.components.SingletonComponent;

/**
 * Receives "Stop for today" from the live notification: its button, and swiping it away on Android 14.
 * A broadcast is used instead of a service intent, so it works whatever the app's state is.
 */
public class StationLiveStopReceiver extends BroadcastReceiver {

    /** Action of the intent the notification fires. */
    public static final String ACTION_STOP_TODAY = "com.h2ok.prannsss.app.action.STATION_LIVE_STOP_TODAY";

    /** Reaches the controller from a receiver, which Hilt does not inject here. */
    @EntryPoint
    @InstallIn(SingletonComponent.class)
    interface ControllerEntryPoint {

        StationLiveController controller();
    }

    @Override
    public void onReceive(@NonNull Context context, @NonNull Intent intent) {
        if (!ACTION_STOP_TODAY.equals(intent.getAction())) {
            return;
        }
        EntryPointAccessors.fromApplication(context.getApplicationContext(), ControllerEntryPoint.class)
                .controller().stopForToday();
    }
}
