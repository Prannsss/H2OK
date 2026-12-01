package com.h2ok.prannsss.app.di;

import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.order.OrderDraftPricer;
import com.h2ok.prannsss.app.domain.order.OrderPlacementBuilder;
import com.h2ok.prannsss.app.domain.order.ReorderBuilder;
import com.h2ok.prannsss.app.ui.buyer.order.DelayedExecutor;
import com.h2ok.prannsss.app.ui.buyer.order.HandlerDelayedExecutor;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.Random;

/** Provides the pure buyer-ordering classes and the demo-payment timer so ViewModels can have them injected. */
@Module
@InstallIn(SingletonComponent.class)
public final class BuyerOrderModule {

    private BuyerOrderModule() {
    }

    /** Provides the draft pricer on top of the shared price calculator. */
    @Provides
    static OrderDraftPricer provideOrderDraftPricer() {
        return new OrderDraftPricer(new PriceCalculator());
    }

    /** Provides the order builder, using the app clock and a secure random source. */
    @Provides
    static OrderPlacementBuilder provideOrderPlacementBuilder(OrderDraftPricer pricer, Clock clock) {
        Random random = new SecureRandom();
        return new OrderPlacementBuilder(pricer, clock, random);
    }

    /** Provides the reorder builder. */
    @Provides
    static ReorderBuilder provideReorderBuilder() {
        return new ReorderBuilder();
    }

    /** Provides the main-thread timer used by the demo pay sheet. */
    @Provides
    static DelayedExecutor provideDelayedExecutor() {
        return new HandlerDelayedExecutor();
    }
}
