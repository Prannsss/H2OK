package com.h2ok.prannsss.app.work;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

/** Binds the WorkManager-backed parts of the schedule jobs. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class WorkModule {

    /** Binds the job scheduler. */
    @Binds
    abstract JobScheduler bindJobScheduler(WorkManagerJobScheduler impl);

    /** Binds the waiting-reminder queue. */
    @Binds
    abstract ReminderQueue bindReminderQueue(WorkManagerReminderQueue impl);

    /** Binds the reminder wording. */
    @Binds
    abstract ReminderMessages bindReminderMessages(ResourceReminderMessages impl);
}
