package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Fulfilment;

/** The words of the owner's new-order alert. Buyer alerts reuse the inbox text as stored. */
public interface AlertTexts {

    /**
     * Returns the headline of a new-order alert.
     *
     * @param orderNumber the order number, for example {@code WR-0043}
     * @return for example "New order WR-0043"
     */
    @NonNull
    String newOrderTitle(@NonNull String orderNumber);

    /**
     * Returns the short name of how the order reaches the buyer.
     *
     * @param fulfilment the fulfilment, required
     * @return for example "Delivery"
     */
    @NonNull
    String fulfilmentLabel(@NonNull Fulfilment fulfilment);
}
