package com.h2ok.prannsss.app.ui.owner.inventory;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Quantity;

import java.util.Objects;

/** One catalog product that uses an inventory item, with the amount one sale takes. Immutable. */
public final class UsedByLine {

    private final String productName;
    private final Quantity perSale;

    /**
     * Creates a line.
     *
     * @param productName the product, for example {@code Round 5-gal · Purified}
     * @param perSale how much of the item one sale uses
     */
    public UsedByLine(@NonNull String productName, @NonNull Quantity perSale) {
        this.productName = Objects.requireNonNull(productName, "productName");
        this.perSale = Objects.requireNonNull(perSale, "perSale");
    }

    /**
     * Returns the product name.
     *
     * @return the display name
     */
    @NonNull
    public String getProductName() {
        return productName;
    }

    /**
     * Returns the amount used by one sale.
     *
     * @return the quantity
     */
    @NonNull
    public Quantity getPerSale() {
        return perSale;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof UsedByLine)) {
            return false;
        }
        UsedByLine other = (UsedByLine) o;
        return productName.equals(other.productName) && perSale.equals(other.perSale);
    }

    @Override
    public int hashCode() {
        return Objects.hash(productName, perSale);
    }

    @NonNull
    @Override
    public String toString() {
        return "UsedByLine{" + productName + " x " + perSale.toPlainString() + "}";
    }
}
