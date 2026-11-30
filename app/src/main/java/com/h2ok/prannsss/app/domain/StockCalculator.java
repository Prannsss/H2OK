package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.Recipe;
import com.h2ok.prannsss.app.domain.model.RefillPrice;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** Works out how much stock a cart uses, from the recipes in the catalog. */
public final class StockCalculator {

    /** Creates a calculator. */
    public StockCalculator() {
        // stateless
    }

    /**
     * Sums recipe times count for every cart line.
     *
     * @param catalog the catalog snapshot, required
     * @param cart the cart lines, required
     * @return item id to quantity used, sorted by item id, unmodifiable
     * @throws NotOfferedException if a line is unknown or not offered
     */
    @NonNull
    public Map<String, Quantity> stockUsed(@NonNull Catalog catalog, @NonNull List<CartLine> cart) {
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(cart, "cart");
        Map<String, Quantity> used = new TreeMap<>();
        for (CartLine line : cart) {
            Recipe recipe = recipeFor(catalog, Objects.requireNonNull(line, "cart line"));
            for (Map.Entry<String, Quantity> e : recipe.times(line.getCount()).getItems().entrySet()) {
                used.merge(e.getKey(), e.getValue(), Quantity::plus);
            }
        }
        return Collections.unmodifiableMap(used);
    }

    private static Recipe recipeFor(Catalog catalog, CartLine line) {
        if (line.getKind() == LineKind.REFILL) {
            return catalog.findPrice(line.getSizeId(), line.getWaterTypeId())
                    .map(RefillPrice::getRecipe)
                    .orElseThrow(() -> new NotOfferedException(line.getRefId(), "Refill is not offered"));
        }
        return catalog.findAddon(line.getAddonId()).filter(AddonProduct::isActive)
                .map(AddonProduct::getRecipe)
                .orElseThrow(() -> new NotOfferedException(line.getRefId(), "Add-on is not offered"));
    }
}
