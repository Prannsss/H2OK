package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.AddonProduct;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Converts {@link AddonProduct} to and from an {@code addonProducts} document. */
public final class AddonProductMapper {

    private AddonProductMapper() {
    }

    /**
     * Converts an add-on to stored fields.
     *
     * @param addon the add-on
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull AddonProduct addon) {
        Objects.requireNonNull(addon, "addon");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.NAME, addon.getName());
        map.put(FirestorePaths.PRICE, addon.getPriceCentavos());
        map.put(FirestorePaths.ACTIVE, addon.isActive());
        map.put(FirestorePaths.SORT_ORDER, addon.getSortOrder());
        map.put(FirestorePaths.RECIPE, RecipeMapper.toMap(addon.getRecipe()));
        return map;
    }

    /**
     * Rebuilds an add-on. Active defaults to true, sort order to 0 and the recipe to empty.
     *
     * @param id the document id
     * @param data the document data
     * @return the add-on
     * @throws IllegalArgumentException if a required field is missing or invalid
     */
    @NonNull
    public static AddonProduct fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        return AddonProduct.of(id, MapReader.requireString(data, FirestorePaths.NAME),
                MapReader.number(data, FirestorePaths.PRICE),
                MapReader.bool(data, FirestorePaths.ACTIVE, true),
                FieldCodec.integer(data, FirestorePaths.SORT_ORDER, 0),
                RecipeMapper.fromValue(data.get(FirestorePaths.RECIPE)));
    }
}
