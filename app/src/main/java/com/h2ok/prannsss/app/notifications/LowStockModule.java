package com.h2ok.prannsss.app.notifications;

import com.h2ok.prannsss.app.work.LowStockScheduler;
import com.h2ok.prannsss.app.work.WorkManagerLowStockScheduler;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/** Binds the Android implementations behind the low-stock alert. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class LowStockModule {

    /** Binds the SharedPreferences memory of the announced items. */
    @Binds
    @Singleton
    abstract LowStockPrefs bindLowStockPrefs(SharedPreferencesLowStockPrefs impl);

    /** Binds the resource-backed alert words. */
    @Binds
    @Singleton
    abstract LowStockTexts bindLowStockTexts(ResourceLowStockTexts impl);

    /** Binds the WorkManager scheduler of the daily check. */
    @Binds
    abstract LowStockScheduler bindLowStockScheduler(WorkManagerLowStockScheduler impl);
}
