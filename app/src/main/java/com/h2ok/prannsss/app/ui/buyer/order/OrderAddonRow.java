package com.h2ok.prannsss.app.ui.buyer.order;

import androidx.annotation.NonNull;

import java.util.Objects;

/** One add-on in step 1 with its quantity. */
public final class OrderAddonRow {

    private final String id;
    private final String name;
    private final long priceCentavos;
    private final int quantity;

    OrderAddonRow(@NonNull String id, @NonNull String name, long priceCentavos, int quantity) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.priceCentavos = priceCentavos;
        this.quantity = quantity;
    }

    /** Returns the add-on id. */
    @NonNull
    public String getId() {
        return id;
    }

    /** Returns the add-on name. */
    @NonNull
    public String getName() {
        return name;
    }

    /** Returns the price of one, in centavos. */
    public long getPriceCentavos() {
        return priceCentavos;
    }

    /** Returns how many the buyer wants. */
    public int getQuantity() {
        return quantity;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderAddonRow)) {
            return false;
        }
        OrderAddonRow other = (OrderAddonRow) o;
        return priceCentavos == other.priceCentavos && quantity == other.quantity && id.equals(other.id)
                && name.equals(other.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, priceCentavos, quantity);
    }

    @NonNull
    @Override
    public String toString() {
        return "OrderAddonRow{" + id + " x" + quantity + '}';
    }
}
