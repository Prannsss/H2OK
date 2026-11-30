package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * The price of one refill: a container size times a water type. An inactive price means "Not
 * offered". Immutable; create with {@link #of}.
 */
public final class RefillPrice {

    private static final String ID_SEPARATOR = "_";

    private final String sizeId;
    private final String waterTypeId;
    private final long priceCentavos;
    private final boolean active;
    private final Recipe recipe;

    private RefillPrice(String sizeId, String waterTypeId, long priceCentavos, boolean active, Recipe recipe) {
        this.sizeId = sizeId;
        this.waterTypeId = waterTypeId;
        this.priceCentavos = priceCentavos;
        this.active = active;
        this.recipe = recipe;
    }

    /**
     * Creates a refill price.
     *
     * @param sizeId the container size id, required
     * @param waterTypeId the water type id, required
     * @param priceCentavos the price in centavos, zero or more
     * @param active false for "Not offered"
     * @param recipe the stock used per refill, required
     * @return the refill price
     * @throws IllegalArgumentException if an id is blank or the price is negative
     */
    @NonNull
    public static RefillPrice of(String sizeId, String waterTypeId, long priceCentavos, boolean active,
            @NonNull Recipe recipe) {
        if (priceCentavos < 0) {
            throw new IllegalArgumentException("priceCentavos must be >= 0: " + priceCentavos);
        }
        return new RefillPrice(ModelValidation.id(sizeId, "sizeId"),
                ModelValidation.id(waterTypeId, "waterTypeId"),
                priceCentavos, active, Objects.requireNonNull(recipe, "recipe"));
    }

    /**
     * Builds the document id for a size and water type pair.
     *
     * @param sizeId the container size id
     * @param typeId the water type id
     * @return {@code sizeId_typeId}
     */
    @NonNull
    public static String idFor(@NonNull String sizeId, @NonNull String typeId) {
        return Objects.requireNonNull(sizeId, "sizeId") + ID_SEPARATOR + Objects.requireNonNull(typeId, "typeId");
    }

    /**
     * Returns a copy with a new price.
     *
     * @param value the price in centavos, zero or more
     * @return a new refill price
     */
    public RefillPrice withPrice(long value) {
        return of(sizeId, waterTypeId, value, active, recipe);
    }

    /**
     * Returns a copy with the offered flag changed.
     *
     * @param value false to mark the pair "Not offered"
     * @return a new refill price
     */
    public RefillPrice withActive(boolean value) {
        return new RefillPrice(sizeId, waterTypeId, priceCentavos, value, recipe);
    }

    /**
     * Returns a copy with a new recipe.
     *
     * @param value the stock used per refill, required
     * @return a new refill price
     */
    public RefillPrice withRecipe(@NonNull Recipe value) {
        return new RefillPrice(sizeId, waterTypeId, priceCentavos, active,
                Objects.requireNonNull(value, "recipe"));
    }

    /**
     * Returns the document id, {@code sizeId_typeId}.
     *
     * @return the id
     */
    @NonNull
    public String getId() {
        return idFor(sizeId, waterTypeId);
    }

    /**
     * Returns the container size id.
     *
     * @return the id
     */
    public String getSizeId() {
        return sizeId;
    }

    /**
     * Returns the water type id.
     *
     * @return the id
     */
    public String getWaterTypeId() {
        return waterTypeId;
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
     * Tells whether the pair is offered. False means "Not offered".
     *
     * @return true when offered
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Returns the stock used per refill.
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
        if (!(o instanceof RefillPrice)) {
            return false;
        }
        RefillPrice other = (RefillPrice) o;
        return priceCentavos == other.priceCentavos
                && active == other.active
                && sizeId.equals(other.sizeId)
                && waterTypeId.equals(other.waterTypeId)
                && recipe.equals(other.recipe);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sizeId, waterTypeId, priceCentavos, active, recipe);
    }

    @Override
    public String toString() {
        return "RefillPrice{" + getId() + ", " + priceCentavos + "c, active=" + active + "}";
    }
}
