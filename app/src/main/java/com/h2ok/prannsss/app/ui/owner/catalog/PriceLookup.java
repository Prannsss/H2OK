package com.h2ok.prannsss.app.ui.owner.catalog;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.RefillPrice;

import java.util.Objects;
import java.util.Optional;

/**
 * Finds stored prices in any state. {@link Catalog#findPrice} only returns prices that can be
 * sold now, but the owner edits switched-off prices and hidden sizes too.
 */
final class PriceLookup {

    private PriceLookup() {
    }

    /**
     * Finds the stored price of a size and water type, even when it is switched off.
     *
     * @param catalog the catalog
     * @param sizeId the size id
     * @param typeId the water type id
     * @return the price, or empty when none was ever saved for the pair
     */
    @NonNull
    static Optional<RefillPrice> find(@NonNull Catalog catalog, @NonNull String sizeId,
            @NonNull String typeId) {
        Objects.requireNonNull(catalog, "catalog");
        String id = RefillPrice.idFor(sizeId, typeId);
        for (RefillPrice price : catalog.allPrices()) {
            if (price.getId().equals(id)) {
                return Optional.of(price);
            }
        }
        return Optional.empty();
    }
}
