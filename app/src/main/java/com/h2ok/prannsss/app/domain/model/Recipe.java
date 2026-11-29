package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * What one sale of a product uses from stock: inventory item id to quantity. Zero entries are
 * dropped and entries are sorted by item id. Immutable.
 */
public final class Recipe {

    private static final Recipe EMPTY = new Recipe(new TreeMap<>());

    private final Map<String, Quantity> items;

    private Recipe(TreeMap<String, Quantity> items) {
        this.items = Collections.unmodifiableMap(items);
    }

    /**
     * Returns a recipe that uses nothing from stock.
     *
     * @return the empty recipe
     */
    @NonNull
    public static Recipe empty() {
        return EMPTY;
    }

    /**
     * Creates a recipe from item quantities. Zero entries are dropped.
     *
     * @param items item id to quantity, required, quantities not negative
     * @return the recipe
     * @throws IllegalArgumentException if a quantity is negative or an item id is blank
     */
    @NonNull
    public static Recipe of(@NonNull Map<String, Quantity> items) {
        Objects.requireNonNull(items, "items");
        TreeMap<String, Quantity> kept = new TreeMap<>();
        for (Map.Entry<String, Quantity> e : items.entrySet()) {
            String itemId = ModelValidation.id(e.getKey(), "itemId");
            Quantity qty = Objects.requireNonNull(e.getValue(), "quantity");
            requireNotNegative(itemId, qty);
            if (!qty.isZero()) {
                kept.put(itemId, qty);
            }
        }
        return kept.isEmpty() ? EMPTY : new Recipe(kept);
    }

    /**
     * Returns the items used, sorted by item id.
     *
     * @return an unmodifiable map
     */
    @NonNull
    public Map<String, Quantity> getItems() {
        return items;
    }

    /**
     * Returns the quantity used of one item.
     *
     * @param itemId the inventory item id, required
     * @return the quantity, or zero when the item is not in the recipe
     */
    @NonNull
    public Quantity quantityOf(@NonNull String itemId) {
        return items.getOrDefault(Objects.requireNonNull(itemId, "itemId"), Quantity.ZERO);
    }

    /**
     * Returns a copy with one item set. A zero quantity removes the item.
     *
     * @param itemId the inventory item id, required
     * @param qty the quantity per sale, required, not negative
     * @return a new recipe
     * @throws IllegalArgumentException if the quantity is negative
     */
    @NonNull
    public Recipe with(@NonNull String itemId, @NonNull Quantity qty) {
        String id = ModelValidation.id(itemId, "itemId");
        Objects.requireNonNull(qty, "qty");
        requireNotNegative(id, qty);
        TreeMap<String, Quantity> copy = new TreeMap<>(items);
        if (qty.isZero()) {
            copy.remove(id);
        } else {
            copy.put(id, qty);
        }
        return new Recipe(copy);
    }

    /**
     * Returns a copy without one item.
     *
     * @param itemId the inventory item id, required
     * @return a new recipe
     */
    @NonNull
    public Recipe without(@NonNull String itemId) {
        TreeMap<String, Quantity> copy = new TreeMap<>(items);
        copy.remove(Objects.requireNonNull(itemId, "itemId"));
        return new Recipe(copy);
    }

    /**
     * Scales every quantity by a sale count, for example two containers sold at once.
     *
     * @param count the number of units, zero or more
     * @return a new recipe with every quantity multiplied
     * @throws IllegalArgumentException if the count is negative
     */
    @NonNull
    public Recipe times(long count) {
        if (count < 0) {
            throw new IllegalArgumentException("count must be >= 0: " + count);
        }
        LinkedHashMap<String, Quantity> scaled = new LinkedHashMap<>();
        for (Map.Entry<String, Quantity> e : items.entrySet()) {
            scaled.put(e.getKey(), e.getValue().times(count));
        }
        return of(scaled);
    }

    /**
     * Tells whether the recipe uses nothing from stock.
     *
     * @return true when there are no items
     */
    public boolean isEmpty() {
        return items.isEmpty();
    }

    private static void requireNotNegative(String itemId, Quantity qty) {
        if (qty.isNegative()) {
            throw new IllegalArgumentException("recipe quantity must not be negative for " + itemId);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Recipe)) {
            return false;
        }
        return items.equals(((Recipe) o).items);
    }

    @Override
    public int hashCode() {
        return items.hashCode();
    }

    @Override
    public String toString() {
        return "Recipe" + items;
    }
}
