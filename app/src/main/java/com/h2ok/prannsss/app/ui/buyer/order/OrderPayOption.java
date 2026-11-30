package com.h2ok.prannsss.app.ui.buyer.order;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.util.Objects;

/**
 * One payment method in step 3. Utang is only listed when the station turned credit on for the
 * buyer; it is disabled when the order does not fit the remaining limit.
 */
public final class OrderPayOption {

    private final PaymentMethod method;
    private final boolean selected;
    private final boolean enabled;
    private final long overLimitByCentavos;
    private final long availableCentavos;

    OrderPayOption(@NonNull PaymentMethod method, boolean selected, boolean enabled,
            long overLimitByCentavos, long availableCentavos) {
        this.method = Objects.requireNonNull(method, "method");
        this.selected = selected;
        this.enabled = enabled;
        this.overLimitByCentavos = overLimitByCentavos;
        this.availableCentavos = availableCentavos;
    }

    /** Returns the payment method. */
    @NonNull
    public PaymentMethod getMethod() {
        return method;
    }

    /** Returns true when this is the chosen method. */
    public boolean isSelected() {
        return selected;
    }

    /** Returns false when the method cannot be used for this order. */
    public boolean isEnabled() {
        return enabled;
    }

    /** Returns how far an utang order is over the remaining limit, or 0. */
    public long getOverLimitByCentavos() {
        return overLimitByCentavos;
    }

    /** Returns the remaining utang credit; only meaningful for UTANG. */
    public long getAvailableCentavos() {
        return availableCentavos;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderPayOption)) {
            return false;
        }
        OrderPayOption other = (OrderPayOption) o;
        return selected == other.selected && enabled == other.enabled && method == other.method
                && overLimitByCentavos == other.overLimitByCentavos
                && availableCentavos == other.availableCentavos;
    }

    @Override
    public int hashCode() {
        return Objects.hash(method, selected, enabled, overLimitByCentavos, availableCentavos);
    }

    @NonNull
    @Override
    public String toString() {
        return "OrderPayOption{" + method + (selected ? " selected" : "") + (enabled ? "" : " disabled") + '}';
    }
}
