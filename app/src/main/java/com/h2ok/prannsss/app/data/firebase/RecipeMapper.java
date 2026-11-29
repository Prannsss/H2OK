package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.Recipe;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Converts a {@link Recipe} to and from a map of item id to milli-units. */
public final class RecipeMapper {

    private RecipeMapper() {
    }

    /**
     * Converts a recipe to a stored map.
     *
     * @param recipe the recipe
     * @return a mutable map of item id to milli quantity
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull Recipe recipe) {
        Objects.requireNonNull(recipe, "recipe");
        Map<String, Object> out = new HashMap<>();
        for (Map.Entry<String, Quantity> e : recipe.getItems().entrySet()) {
            out.put(e.getKey(), e.getValue().getMilli());
        }
        return out;
    }

    /**
     * Rebuilds a recipe; a missing value (null) is an empty recipe.
     *
     * @param value the stored value
     * @return the recipe
     * @throws IllegalArgumentException if the value is not a map of numbers
     */
    @NonNull
    public static Recipe fromValue(Object value) {
        if (value == null) {
            return Recipe.empty();
        }
        Map<String, Object> raw = MapReader.map(value, "recipe");
        Map<String, Quantity> items = new HashMap<>();
        for (String itemId : raw.keySet()) {
            items.put(itemId, FieldCodec.quantity(raw, itemId));
        }
        return Recipe.of(items);
    }
}
