package com.h2ok.prannsss.app.di;

import com.h2ok.prannsss.app.data.notify.ResourceNoticeTexts;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.order.CompletionBuilder;
import com.h2ok.prannsss.app.domain.order.NoticeTexts;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import java.time.Clock;
import javax.inject.Singleton;

/**
 * Provides the Stage 5 order-handling services: the completion builder and the notice texts. The
 * transitions and the queue are static pure classes and need no binding; {@code SaleReversal} comes
 * from {@link SalesModule}.
 */
@Module
@InstallIn(SingletonComponent.class)
public abstract class OrderHandlingModule {

    /** Binds the resource-backed texts for buyer notifications. */
    @Binds
    @Singleton
    abstract NoticeTexts bindNoticeTexts(ResourceNoticeTexts impl);

    /** Provides the builder that completes an app order, using the app clock. */
    @Provides
    static CompletionBuilder provideCompletionBuilder(Clock clock) {
        return new CompletionBuilder(new StockCalculator(), clock);
    }
}
