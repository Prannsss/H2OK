package com.h2ok.prannsss.app.ui.buyer.order;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.util.Objects;

/** Asks the screen to open the demo pay sheet for a GCash or Maya order. */
public final class DemoPayRequest {

    private final PaymentMethod method;
    private final long amountCentavos;

    /**
     * Creates a request.
     *
     * @param method GCASH or MAYA
     * @param amountCentavos the amount to "pay"
     */
    public DemoPayRequest(@NonNull PaymentMethod method, long amountCentavos) {
        this.method = Objects.requireNonNull(method, "method");
        if (!method.isDemo()) {
            throw new IllegalArgumentException("Not a demo e-wallet: " + method);
        }
        this.amountCentavos = amountCentavos;
    }

    /** Returns GCASH or MAYA. */
    @NonNull
    public PaymentMethod getMethod() {
        return method;
    }

    /** Returns the amount to "pay", in centavos. */
    public long getAmountCentavos() {
        return amountCentavos;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DemoPayRequest)) {
            return false;
        }
        DemoPayRequest other = (DemoPayRequest) o;
        return amountCentavos == other.amountCentavos && method == other.method;
    }

    @Override
    public int hashCode() {
        return Objects.hash(method, amountCentavos);
    }

    @NonNull
    @Override
    public String toString() {
        return "DemoPayRequest{" + method + ", " + amountCentavos + '}';
    }
}
