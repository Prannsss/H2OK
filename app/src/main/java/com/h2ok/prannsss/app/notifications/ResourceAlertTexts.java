package com.h2ok.prannsss.app.notifications;

import android.content.Context;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.Fulfilment;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link AlertTexts} read from the string resources. */
@Singleton
public final class ResourceAlertTexts implements AlertTexts {

    private final Context context;

    /**
     * Creates the texts.
     *
     * @param context the application context, required
     */
    @Inject
    public ResourceAlertTexts(@NonNull @ApplicationContext Context context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @NonNull
    @Override
    public String newOrderTitle(@NonNull String orderNumber) {
        return context.getString(R.string.alert_new_order_title, Objects.requireNonNull(orderNumber, "orderNumber"));
    }

    @NonNull
    @Override
    public String fulfilmentLabel(@NonNull Fulfilment fulfilment) {
        switch (Objects.requireNonNull(fulfilment, "fulfilment")) {
            case DELIVERY:
                return context.getString(R.string.alert_fulfilment_delivery);
            case FETCH_REFILL:
                return context.getString(R.string.alert_fulfilment_fetch);
            case PICKUP:
            default:
                return context.getString(R.string.alert_fulfilment_pickup);
        }
    }
}
