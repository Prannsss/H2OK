package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.data.net.NetworkStatus;

import java.util.ArrayList;
import java.util.List;

/** Test double whose connectivity the test controls. Online by default. */
public class FakeNetworkStatus implements NetworkStatus {

    private boolean online = true;
    private final List<OnlineListener> listeners = new ArrayList<>();

    /** Sets whether the device counts as online; listeners hear about a change. */
    public void setOnline(boolean online) {
        boolean changed = this.online != online;
        this.online = online;
        if (changed) {
            for (OnlineListener listener : new ArrayList<>(listeners)) {
                listener.onOnlineChanged(online);
            }
        }
    }

    /** Returns how many listeners are registered. */
    public int listenerCount() {
        return listeners.size();
    }

    @Override
    public boolean isOnline() {
        return online;
    }

    @Override
    public void addOnlineListener(@NonNull OnlineListener listener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    @Override
    public void removeOnlineListener(@NonNull OnlineListener listener) {
        listeners.remove(listener);
    }
}
