package com.h2ok.prannsss.app.smoke;

import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import androidx.test.core.app.ApplicationProvider;

import org.robolectric.shadows.ShadowConnectivityManager;
import org.robolectric.shadows.ShadowNetwork;
import org.robolectric.shadows.ShadowNetworkCapabilities;

/** Makes the real connectivity check say "online", for smoke tests that save something. */
final class SmokeNetwork {

    private static final int TEST_NET_ID = 100;

    private SmokeNetwork() {
    }

    /** Gives the active network the internet and validated capabilities. */
    static void goOnline() {
        Application app = ApplicationProvider.getApplicationContext();
        ConnectivityManager manager = app.getSystemService(ConnectivityManager.class);
        ShadowConnectivityManager shadow = shadowOf(manager);
        Network network = manager.getActiveNetwork();
        if (network == null) {
            network = ShadowNetwork.newInstance(TEST_NET_ID);
        }
        NetworkCapabilities capabilities = ShadowNetworkCapabilities.newInstance();
        shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        shadow.setNetworkCapabilities(network, capabilities);
        shadow.setDefaultNetworkActive(true);
    }
}
