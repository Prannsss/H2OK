package com.h2ok.prannsss.app.di;

import com.h2ok.prannsss.app.domain.order.OrderDraftPricer;
import com.h2ok.prannsss.app.domain.schedule.OccurrencePlanner;
import com.h2ok.prannsss.app.domain.schedule.ReminderPlanner;
import com.h2ok.prannsss.app.domain.schedule.ScheduleOrderBuilder;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import java.security.SecureRandom;
import java.time.Clock;

/** Provides the pure Stage 6 schedule classes so ViewModels and workers can have them injected. */
@Module
@InstallIn(SingletonComponent.class)
public final class ScheduleModule {

    private ScheduleModule() {
    }

    /** Provides the planner that decides which scheduled orders to create. */
    @Provides
    static OccurrencePlanner provideOccurrencePlanner(OrderDraftPricer pricer) {
        return new OccurrencePlanner(pricer);
    }

    /** Provides the builder of scheduled orders, using the app clock and a secure random source. */
    @Provides
    static ScheduleOrderBuilder provideScheduleOrderBuilder(OrderDraftPricer pricer, Clock clock) {
        return new ScheduleOrderBuilder(pricer, clock, new SecureRandom());
    }

    /** Provides the reminder planner. */
    @Provides
    static ReminderPlanner provideReminderPlanner() {
        return new ReminderPlanner();
    }
}
