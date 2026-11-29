package com.h2ok.prannsss.app.data.fake;

import com.h2ok.prannsss.app.data.net.NetworkStatus;

/** Test double whose connectivity the test controls. Online by default. */
public class FakeNetworkStatus implements NetworkStatus {

    private boolean online = true;

    /** Sets whether the device counts as online. */
    public void setOnline(boolean online) {
        this.online = online;
    }

    @Override
    public boolean isOnline() {
        return online;
    }
}
