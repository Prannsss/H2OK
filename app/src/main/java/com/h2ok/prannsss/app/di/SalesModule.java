package com.h2ok.prannsss.app.di;

import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.SaleBuilder;
import com.h2ok.prannsss.app.domain.SaleReversal;
import com.h2ok.prannsss.app.domain.StockCalculator;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.Random;

/** Provides the pure counter-sale classes so ViewModels can have them injected. */
@Module
@InstallIn(SingletonComponent.class)
public final class SalesModule {

    private SalesModule() {
    }

    /** Provides the sale builder, using the app clock and a secure random source. */
    @Provides
    static SaleBuilder provideSaleBuilder(Clock clock) {
        Random random = new SecureRandom();
        return new SaleBuilder(new PriceCalculator(), new StockCalculator(), clock, random);
    }

    /** Provides the void calculator. */
    @Provides
    static SaleReversal provideSaleReversal() {
        return new SaleReversal();
    }
}
