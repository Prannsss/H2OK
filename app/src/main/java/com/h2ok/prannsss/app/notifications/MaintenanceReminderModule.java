package com.h2ok.prannsss.app.notifications;

import com.h2ok.prannsss.app.work.MaintenanceReminderScheduler;
import com.h2ok.prannsss.app.work.WorkManagerMaintenanceReminderScheduler;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/** Binds the Android implementations behind the maintenance reminder. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class MaintenanceReminderModule {

    /** Binds the resource-backed reminder words. */
    @Binds
    @Singleton
    abstract MaintenanceReminderTexts bindMaintenanceReminderTexts(ResourceMaintenanceReminderTexts impl);

    /** Binds the WorkManager scheduler of the reminder. */
    @Binds
    abstract MaintenanceReminderScheduler bindMaintenanceReminderScheduler(
            WorkManagerMaintenanceReminderScheduler impl);
}
