package com.h2ok.prannsss.app.data.net;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArraySet;

import javax.inject.Inject;

/** {@link NetworkStatus} backed by the system {@link ConnectivityManager}. */
public final class ConnectivityNetworkStatus implements NetworkStatus {

    private final ConnectivityManager connectivityManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final CopyOnWriteArraySet<OnlineListener> listeners = new CopyOnWriteArraySet<>();
    private final Object callbackLock = new Object();
    private ConnectivityManager.NetworkCallback callback;
    private boolean lastOnline;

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
        return isValidated(connectivityManager.getNetworkCapabilities(network));
    }

    @Override
    public void addOnlineListener(@NonNull OnlineListener listener) {
        Objects.requireNonNull(listener, "listener");
        listeners.add(listener);
        startWatching();
    }

    @Override
    public void removeOnlineListener(@NonNull OnlineListener listener) {
        Objects.requireNonNull(listener, "listener");
        listeners.remove(listener);
        if (listeners.isEmpty()) {
            stopWatching();
        }
    }

    private static boolean isValidated(NetworkCapabilities capabilities) {
        return capabilities != null
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    private void startWatching() {
        if (connectivityManager == null) {
            return;
        }
        synchronized (callbackLock) {
            if (callback != null) {
                return;
            }
            lastOnline = isOnline();
            callback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onCapabilitiesChanged(@NonNull Network network,
                        @NonNull NetworkCapabilities capabilities) {
                    publish(isValidated(capabilities));
                }

                @Override
                public void onLost(@NonNull Network network) {
                    publish(false);
                }
            };
            connectivityManager.registerDefaultNetworkCallback(callback, mainHandler);
        }
    }

    private void stopWatching() {
        synchronized (callbackLock) {
            if (callback != null && connectivityManager != null) {
                connectivityManager.unregisterNetworkCallback(callback);
            }
            callback = null;
        }
    }

    private void publish(boolean online) {
        synchronized (callbackLock) {
            if (online == lastOnline) {
                return;
            }
            lastOnline = online;
        }
        for (OnlineListener listener : listeners) {
            listener.onOnlineChanged(online);
        }
    }
}
