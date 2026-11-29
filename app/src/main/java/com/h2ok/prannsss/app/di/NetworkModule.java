package com.h2ok.prannsss.app.di;

import com.h2ok.prannsss.app.data.net.ConnectivityNetworkStatus;
import com.h2ok.prannsss.app.data.net.NetworkStatus;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/** Binds the connectivity check. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class NetworkModule {

    /** Binds the ConnectivityManager implementation. */
    @Binds
    @Singleton
    abstract NetworkStatus bindNetworkStatus(ConnectivityNetworkStatus impl);
}
