package com.h2ok.prannsss.app.ui.owner.sales;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.time.Instant;
import java.util.Objects;

/** One row of today's sales list: number, time, items, total, payment and whether it is voided. */
public final class SaleRowModel {

    private final String orderId;
    private final String numberText;
    private final boolean numberPending;
    private final Instant createdAt;
    private final String itemSummary;
    private final long totalCentavos;
    private final PaymentMethod paymentMethod;
    private final boolean voided;

    private SaleRowModel(Order order) {
        this.orderId = order.getId();
        this.numberText = order.getNumber().getValue();
        this.numberPending = order.isNumberPending();
        this.createdAt = order.getCreatedAt();
        this.itemSummary = SaleItemSummary.of(order.getLines());
        this.totalCentavos = order.getTotalCentavos();
        this.paymentMethod = order.getPaymentMethod();
        this.voided = order.getStatus() == OrderStatus.VOIDED;
    }

    /**
     * Makes the row of an order.
     *
     * @param order the order
     * @return the row
     */
    @NonNull
    public static SaleRowModel from(@NonNull Order order) {
        return new SaleRowModel(Objects.requireNonNull(order, "order"));
    }

    /**
     * Returns the order id.
     *
     * @return the id
     */
    @NonNull
    public String getOrderId() {
        return orderId;
    }

    /**
     * Returns the order number text.
     *
     * @return the number, such as {@code WR-0042}
     */
    @NonNull
    public String getNumberText() {
        return numberText;
    }

    /**
     * Tells whether the number is still pending.
     *
     * @return true while the number is pending
     */
    public boolean isNumberPending() {
        return numberPending;
    }

    /**
     * Returns when the sale was made.
     *
     * @return the moment
     */
    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the one-line summary of the items.
     *
     * @return for example {@code 2× Round 5-gal · Purified, 1× Cap}
     */
    @NonNull
    public String getItemSummary() {
        return itemSummary;
    }

    /**
     * Returns the total.
     *
     * @return centavos
     */
    public long getTotalCentavos() {
        return totalCentavos;
    }

    /**
     * Returns how the sale was paid.
     *
     * @return the method
     */
    @NonNull
    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    /**
     * Tells whether the sale was voided.
     *
     * @return true when voided
     */
    public boolean isVoided() {
        return voided;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SaleRowModel)) {
            return false;
        }
        SaleRowModel other = (SaleRowModel) o;
        return numberPending == other.numberPending && totalCentavos == other.totalCentavos
                && voided == other.voided && orderId.equals(other.orderId)
                && numberText.equals(other.numberText) && createdAt.equals(other.createdAt)
                && itemSummary.equals(other.itemSummary) && paymentMethod == other.paymentMethod;
    }

    @Override
    public int hashCode() {
        return Objects.hash(orderId, numberText, numberPending, createdAt, itemSummary,
                totalCentavos, paymentMethod, voided);
    }

    @NonNull
    @Override
    public String toString() {
        return "SaleRowModel{" + numberText + ", total=" + totalCentavos
                + (voided ? ", VOIDED" : "") + '}';
    }
}
