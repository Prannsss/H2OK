package com.h2ok.prannsss.app.ui.buyer.order;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/** One container size in step 1: its quantity and whether it can be ordered with the chosen water. */
public final class OrderSizeRow {

    private final String id;
    private final String name;
    private final int quantity;
    private final boolean enabled;
    private final Long priceCentavos;
    private final boolean priceIsFrom;
    private final String notOfferedTypeName;

    OrderSizeRow(@NonNull String id, @NonNull String name, int quantity, boolean enabled,
            @Nullable Long priceCentavos, boolean priceIsFrom, @Nullable String notOfferedTypeName) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.quantity = quantity;
        this.enabled = enabled;
        this.priceCentavos = priceCentavos;
        this.priceIsFrom = priceIsFrom;
        this.notOfferedTypeName = notOfferedTypeName;
    }

    /** Returns the size id. */
    @NonNull
    public String getId() {
        return id;
    }

    /** Returns the size name, for example "Round 5-gal". */
    @NonNull
    public String getName() {
        return name;
    }

    /** Returns how many the buyer wants. */
    public int getQuantity() {
        return quantity;
    }

    /** Returns false when the chosen water type is not offered in this size. */
    public boolean isEnabled() {
        return enabled;
    }

    /** Returns the price of one refill, or null when nothing is offered. */
    @Nullable
    public Long getPriceCentavos() {
        return priceCentavos;
    }

    /** Returns true when {@link #getPriceCentavos()} is the lowest of several water types. */
    public boolean isPriceFrom() {
        return priceIsFrom;
    }

    /** Returns the name of the water type that is not offered in this size, or null. */
    @Nullable
    public String getNotOfferedTypeName() {
        return notOfferedTypeName;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderSizeRow)) {
            return false;
        }
        OrderSizeRow other = (OrderSizeRow) o;
        return quantity == other.quantity && enabled == other.enabled && priceIsFrom == other.priceIsFrom
                && id.equals(other.id) && name.equals(other.name)
                && Objects.equals(priceCentavos, other.priceCentavos)
                && Objects.equals(notOfferedTypeName, other.notOfferedTypeName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, quantity, enabled, priceCentavos, priceIsFrom, notOfferedTypeName);
    }

    @NonNull
    @Override
    public String toString() {
        return "OrderSizeRow{" + id + " x" + quantity + (enabled ? "" : " disabled") + '}';
    }
}
