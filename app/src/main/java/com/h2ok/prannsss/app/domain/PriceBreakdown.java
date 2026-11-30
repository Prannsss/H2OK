package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Fulfilment;

import java.util.List;
import java.util.Objects;

/** The immutable result of pricing a cart. All amounts are centavos. */
public final class PriceBreakdown {

    private final List<PricedLine> lines;
    private final long subtotalCentavos;
    private final long deliveryFeeCentavos;
    private final long fetchFeeCentavos;
    private final long depositCentavos;
    private final long totalCentavos;
    private final int containerCount;
    private final int borrowedGallons;
    private final Fulfilment fulfilment;

    PriceBreakdown(List<PricedLine> lines, long subtotalCentavos, long deliveryFeeCentavos,
            long fetchFeeCentavos, long depositCentavos, long totalCentavos, int containerCount,
            int borrowedGallons, Fulfilment fulfilment) {
        this.lines = List.copyOf(lines);
        this.subtotalCentavos = subtotalCentavos;
        this.deliveryFeeCentavos = deliveryFeeCentavos;
        this.fetchFeeCentavos = fetchFeeCentavos;
        this.depositCentavos = depositCentavos;
        this.totalCentavos = totalCentavos;
        this.containerCount = containerCount;
        this.borrowedGallons = borrowedGallons;
        this.fulfilment = Objects.requireNonNull(fulfilment, "fulfilment");
    }

    /**
     * Returns the priced lines, merged by reference id.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<PricedLine> getLines() {
        return lines;
    }

    /**
     * Returns the sum of all line totals.
     *
     * @return centavos
     */
    public long getSubtotalCentavos() {
        return subtotalCentavos;
    }

    /**
     * Returns the delivery fee (zero unless delivery).
     *
     * @return centavos
     */
    public long getDeliveryFeeCentavos() {
        return deliveryFeeCentavos;
    }

    /**
     * Returns the Fetch and Refill fee (zero unless fetch and refill).
     *
     * @return centavos
     */
    public long getFetchFeeCentavos() {
        return fetchFeeCentavos;
    }

    /**
     * Returns the deposit for borrowed gallons.
     *
     * @return centavos
     */
    public long getDepositCentavos() {
        return depositCentavos;
    }

    /**
     * Returns subtotal plus fees plus deposit.
     *
     * @return centavos
     */
    public long getTotalCentavos() {
        return totalCentavos;
    }

    /**
     * Returns the number of containers in the cart (refills only).
     *
     * @return the container count
     */
    public int getContainerCount() {
        return containerCount;
    }

    /**
     * Returns how many gallons the customer borrows.
     *
     * @return zero up to the container count
     */
    public int getBorrowedGallons() {
        return borrowedGallons;
    }

    /**
     * Returns how the order is fulfilled.
     *
     * @return the fulfilment
     */
    @NonNull
    public Fulfilment getFulfilment() {
        return fulfilment;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PriceBreakdown)) {
            return false;
        }
        PriceBreakdown other = (PriceBreakdown) o;
        return subtotalCentavos == other.subtotalCentavos
                && deliveryFeeCentavos == other.deliveryFeeCentavos
                && fetchFeeCentavos == other.fetchFeeCentavos
                && depositCentavos == other.depositCentavos
                && totalCentavos == other.totalCentavos
                && containerCount == other.containerCount
                && borrowedGallons == other.borrowedGallons
                && fulfilment == other.fulfilment && lines.equals(other.lines);
    }

    @Override
    public int hashCode() {
        return Objects.hash(lines, subtotalCentavos, deliveryFeeCentavos, fetchFeeCentavos,
                depositCentavos, totalCentavos, containerCount, borrowedGallons, fulfilment);
    }

    @Override
    public String toString() {
        return "PriceBreakdown{total=" + totalCentavos + ", subtotal=" + subtotalCentavos
                + ", delivery=" + deliveryFeeCentavos + ", fetch=" + fetchFeeCentavos
                + ", deposit=" + depositCentavos + ", lines=" + lines + '}';
    }
}
