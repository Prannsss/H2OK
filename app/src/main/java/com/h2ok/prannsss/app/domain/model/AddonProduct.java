package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;

import java.util.Objects;

/** A product sold alongside refills, such as a cap or a new container. Immutable. */
public final class AddonProduct {

    private final String id;
    private final String name;
    private final long priceCentavos;
    private final boolean active;
    private final int sortOrder;
    private final Recipe recipe;

    private AddonProduct(String id, String name, long priceCentavos, boolean active, int sortOrder,
            Recipe recipe) {
        this.id = id;
        this.name = name;
        this.priceCentavos = priceCentavos;
        this.active = active;
        this.sortOrder = sortOrder;
        this.recipe = recipe;
    }

    /**
     * Creates an add-on product.
     *
     * @param id the document id, required, not blank
     * @param name the display name, required, 1 to 40 characters
     * @param priceCentavos the price in centavos, zero or more
     * @param active false to hide the product from new carts
     * @param sortOrder the position in lists, lower first
     * @param recipe the stock used per sale, required
     * @return the add-on product
     * @throws IllegalArgumentException if a text is invalid or the price is negative
     */
    @NonNull
    public static AddonProduct of(String id, String name, long priceCentavos, boolean active, int sortOrder,
            @NonNull Recipe recipe) {
        if (priceCentavos < 0) {
            throw new IllegalArgumentException("priceCentavos must be >= 0: " + priceCentavos);
        }
        return new AddonProduct(ModelValidation.id(id, "id"), ModelValidation.name(name, "name"),
                priceCentavos, active, sortOrder, Objects.requireNonNull(recipe, "recipe"));
    }

    /**
     * Returns a copy with a new price.
     *
     * @param value the price in centavos, zero or more
     * @return a new add-on product
     */
    public AddonProduct withPrice(long value) {
        return of(id, name, value, active, sortOrder, recipe);
    }

    /**
     * Returns a copy with the active flag changed.
     *
     * @param value true to offer the product
     * @return a new add-on product
     */
    public AddonProduct withActive(boolean value) {
        return new AddonProduct(id, name, priceCentavos, value, sortOrder, recipe);
    }

    /**
     * Returns a copy with a new position.
     *
     * @param value the sort order, lower first
     * @return a new add-on product
     */
    public AddonProduct withSortOrder(int value) {
        return new AddonProduct(id, name, priceCentavos, active, value, recipe);
    }

    /**
     * Returns a copy with a new recipe.
     *
     * @param value the stock used per sale, required
     * @return a new add-on product
     */
    public AddonProduct withRecipe(@NonNull Recipe value) {
        return new AddonProduct(id, name, priceCentavos, active, sortOrder,
                Objects.requireNonNull(value, "recipe"));
    }

    /**
     * Returns the document id.
     *
     * @return the id
     */
    public String getId() {
        return id;
    }

    /**
     * Returns the display name.
     *
     * @return for example {@code Cap}
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the price.
     *
     * @return amount in centavos
     */
    public long getPriceCentavos() {
        return priceCentavos;
    }

    /**
     * Tells whether the product is offered.
     *
     * @return true when active
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Returns the position in lists.
     *
     * @return the sort order
     */
    public int getSortOrder() {
        return sortOrder;
    }

    /**
     * Returns the stock used per sale.
     *
     * @return the recipe
     */
    @NonNull
    public Recipe getRecipe() {
        return recipe;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AddonProduct)) {
            return false;
        }
        AddonProduct other = (AddonProduct) o;
        return priceCentavos == other.priceCentavos
                && active == other.active
                && sortOrder == other.sortOrder
                && id.equals(other.id)
                && name.equals(other.name)
                && recipe.equals(other.recipe);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, priceCentavos, active, sortOrder, recipe);
    }

    @Override
    public String toString() {
        return "AddonProduct{" + id + ", " + name + ", " + priceCentavos + "c, active=" + active + "}";
    }
}
