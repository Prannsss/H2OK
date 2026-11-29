package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.RefillPrice;

import java.util.Objects;

/** One immutable line of a cart: a refill or an add-on, with a count. */
public final class CartLine {

    private final LineKind kind;
    private final String sizeId;
    private final String waterTypeId;
    private final String addonId;
    private final int count;

    private CartLine(LineKind kind, String sizeId, String waterTypeId, String addonId, int count) {
        if (count < 1) {
            throw new IllegalArgumentException("count must be >= 1: " + count);
        }
        this.kind = kind;
        this.sizeId = sizeId;
        this.waterTypeId = waterTypeId;
        this.addonId = addonId;
        this.count = count;
    }

    /**
     * Creates a refill line.
     *
     * @param sizeId the container size id, required
     * @param waterTypeId the water type id, required
     * @param count the number of containers, at least 1
     * @return the line
     */
    @NonNull
    public static CartLine refill(@NonNull String sizeId, @NonNull String waterTypeId, int count) {
        return new CartLine(LineKind.REFILL, Objects.requireNonNull(sizeId, "sizeId"),
                Objects.requireNonNull(waterTypeId, "waterTypeId"), null, count);
    }

    /**
     * Creates an add-on line.
     *
     * @param addonId the add-on product id, required
     * @param count the number of items, at least 1
     * @return the line
     */
    @NonNull
    public static CartLine addon(@NonNull String addonId, int count) {
        return new CartLine(LineKind.ADDON, null, null, Objects.requireNonNull(addonId, "addonId"), count);
    }

    /**
     * Returns the kind of line.
     *
     * @return refill or add-on
     */
    @NonNull
    public LineKind getKind() {
        return kind;
    }

    /**
     * Returns the id that identifies what is sold: {@code sizeId_typeId} or the add-on id.
     *
     * @return the reference id
     */
    @NonNull
    public String getRefId() {
        return kind == LineKind.REFILL ? RefillPrice.idFor(sizeId, waterTypeId) : addonId;
    }

    /**
     * Returns the container size id.
     *
     * @return the size id, or null for an add-on
     */
    @Nullable
    public String getSizeId() {
        return sizeId;
    }

    /**
     * Returns the water type id.
     *
     * @return the type id, or null for an add-on
     */
    @Nullable
    public String getWaterTypeId() {
        return waterTypeId;
    }

    /**
     * Returns the add-on id.
     *
     * @return the add-on id, or null for a refill
     */
    @Nullable
    public String getAddonId() {
        return addonId;
    }

    /**
     * Returns the number of units.
     *
     * @return at least 1
     */
    public int getCount() {
        return count;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CartLine)) {
            return false;
        }
        CartLine other = (CartLine) o;
        return count == other.count && kind == other.kind
                && Objects.equals(sizeId, other.sizeId)
                && Objects.equals(waterTypeId, other.waterTypeId)
                && Objects.equals(addonId, other.addonId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, sizeId, waterTypeId, addonId, count);
    }

    @Override
    public String toString() {
        return "CartLine{" + kind + " " + getRefId() + " x" + count + '}';
    }
}
