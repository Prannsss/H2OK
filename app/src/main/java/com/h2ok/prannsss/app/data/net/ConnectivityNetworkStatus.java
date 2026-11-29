package com.h2ok.prannsss.app.data.net;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import androidx.annotation.NonNull;

import dagger.hilt.android.qualifiers.ApplicationContext;

import javax.inject.Inject;

/** {@link NetworkStatus} backed by the system {@link ConnectivityManager}. */
public final class ConnectivityNetworkStatus implements NetworkStatus {

    private final ConnectivityManager connectivityManager;

    /**
     * Creates the status reader.
     *
     * @param appContext the application context
     */
    @Inject
    public ConnectivityNetworkStatus(@ApplicationContext @NonNull Context appContext) {
        this.connectivityManager = appContext.getSystemService(ConnectivityManager.class);
    }

    @Override
    public boolean isOnline() {
        if (connectivityManager == null) {
            return false;
        }
        Network network = connectivityManager.getActiveNetwork();
        if (network == null) {
            return false;
        }
        NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(network);
        return capabilities != null
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }
}
