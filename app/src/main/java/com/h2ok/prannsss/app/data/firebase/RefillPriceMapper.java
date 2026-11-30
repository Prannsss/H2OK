package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.RefillPrice;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Converts {@link RefillPrice} to and from a {@code refillPrices} document. */
public final class RefillPriceMapper {

    private RefillPriceMapper() {
    }

    /**
     * Converts a price to stored fields. The document id is {@link RefillPrice#getId()}.
     *
     * @param price the price
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull RefillPrice price) {
        Objects.requireNonNull(price, "price");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.SIZE_ID, price.getSizeId());
        map.put(FirestorePaths.WATER_TYPE_ID, price.getWaterTypeId());
        map.put(FirestorePaths.PRICE, price.getPriceCentavos());
        map.put(FirestorePaths.ACTIVE, price.isActive());
        map.put(FirestorePaths.RECIPE, RecipeMapper.toMap(price.getRecipe()));
        return map;
    }

    /**
     * Rebuilds a price. Active defaults to true and the recipe to empty.
     *
     * @param data the document data
     * @return the price
     * @throws IllegalArgumentException if a required field is missing or invalid
     */
    @NonNull
    public static RefillPrice fromMap(@NonNull Map<String, Object> data) {
        Objects.requireNonNull(data, "data");
        return RefillPrice.of(MapReader.requireString(data, FirestorePaths.SIZE_ID),
                MapReader.requireString(data, FirestorePaths.WATER_TYPE_ID),
                MapReader.number(data, FirestorePaths.PRICE),
                MapReader.bool(data, FirestorePaths.ACTIVE, true),
                RecipeMapper.fromValue(data.get(FirestorePaths.RECIPE)));
    }
}
