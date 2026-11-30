package com.h2ok.prannsss.app.ui.owner.catalog;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Recipe;

import java.util.List;
import java.util.Objects;

/** Immutable content of the recipe editor: what it edits, the stock items and the saved recipe. */
public final class RecipeEditorData {

    private final String targetName;
    private final List<InventoryItem> items;
    private final Recipe recipe;

    /**
     * Creates the content.
     *
     * @param targetName the product the recipe belongs to, for example "Round 5-gal · Purified"
     * @param items the stock items to choose from
     * @param recipe the recipe as saved now
     */
    public RecipeEditorData(@NonNull String targetName, @NonNull List<InventoryItem> items,
            @NonNull Recipe recipe) {
        this.targetName = Objects.requireNonNull(targetName, "targetName");
        this.items = List.copyOf(Objects.requireNonNull(items, "items"));
        this.recipe = Objects.requireNonNull(recipe, "recipe");
    }

    /** Returns the product name shown under the title. */
    @NonNull
    public String getTargetName() {
        return targetName;
    }

    /** Returns the stock items. */
    @NonNull
    public List<InventoryItem> getItems() {
        return items;
    }

    /** Returns the recipe as saved when the editor opened. */
    @NonNull
    public Recipe getRecipe() {
        return recipe;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RecipeEditorData)) {
            return false;
        }
        RecipeEditorData other = (RecipeEditorData) o;
        return targetName.equals(other.targetName) && items.equals(other.items)
                && recipe.equals(other.recipe);
    }

    @Override
    public int hashCode() {
        return Objects.hash(targetName, items, recipe);
    }

    @NonNull
    @Override
    public String toString() {
        return "RecipeEditorData{" + targetName + ", " + items.size() + " items, " + recipe + '}';
    }
}
