package com.h2ok.prannsss.app.di;

import com.h2ok.prannsss.app.domain.customer.AdjustmentBuilder;
import com.h2ok.prannsss.app.domain.customer.CloseUtang;
import com.h2ok.prannsss.app.domain.customer.ContainerBuilder;
import com.h2ok.prannsss.app.domain.customer.LinkBuilder;
import com.h2ok.prannsss.app.domain.customer.PaymentBuilder;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import java.security.SecureRandom;
import java.time.Clock;

/** Provides the pure customer and utang builders so ViewModels can have them injected. */
@Module
@InstallIn(SingletonComponent.class)
public final class CustomerDomainModule {

    private CustomerDomainModule() {
    }

    /** Provides the payment builder, using the app clock and a secure random source. */
    @Provides
    static PaymentBuilder providePaymentBuilder(Clock clock) {
        return new PaymentBuilder(clock, new SecureRandom());
    }

    /** Provides the adjustment builder. */
    @Provides
    static AdjustmentBuilder provideAdjustmentBuilder(Clock clock) {
        return new AdjustmentBuilder(clock);
    }

    /** Provides the lend and return builder. */
    @Provides
    static ContainerBuilder provideContainerBuilder(Clock clock) {
        return new ContainerBuilder(clock);
    }

    /** Provides the close-utang rule. */
    @Provides
    static CloseUtang provideCloseUtang(Clock clock) {
        return new CloseUtang(clock);
    }

    /** Provides the link builder. */
    @Provides
    static LinkBuilder provideLinkBuilder(Clock clock) {
        return new LinkBuilder(clock);
    }
}
