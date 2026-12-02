package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.InventoryItem;

import java.util.List;

/** The words of the owner's low-stock alert. */
public interface LowStockTexts {

    /**
     * Returns the headline.
     *
     * @param items the items that just dropped, at least one
     * @return for example "Low stock: Caps" or "Low stock: 3 items"
     */
    @NonNull
    String title(@NonNull List<InventoryItem> items);

    /**
     * Returns the detail text.
     *
     * @param items the items that just dropped, at least one
     * @return for example "12 pcs left, reorder at 50 pcs", or one such line per item
     */
    @NonNull
    String body(@NonNull List<InventoryItem> items);
}
