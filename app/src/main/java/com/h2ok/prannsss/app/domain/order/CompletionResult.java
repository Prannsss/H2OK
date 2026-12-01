package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.StockMovement;

import java.util.List;
import java.util.Objects;

/**
 * Everything completing an app order writes, worked out by {@link CompletionBuilder}. Immutable.
 * The repository saves it in one batch: the order, the SALE stock movements with the inventory
 * decrements, the utang charge with the customer's balance, the container lend with the customer's
 * gallons held, the customer's totals, and the buyer's notification.
 */
public final class CompletionResult {

    private final Order order;
    private final List<StockMovement> stockMovements;
    private final CreditEntry creditEntry;
    private final ContainerEntry containerEntry;
    private final long balanceDeltaCentavos;
    private final long spentDeltaCentavos;
    private final int orderCountDelta;

    CompletionResult(Order order, List<StockMovement> stockMovements, CreditEntry creditEntry,
            ContainerEntry containerEntry, long balanceDeltaCentavos, long spentDeltaCentavos,
            int orderCountDelta) {
        this.order = Objects.requireNonNull(order, "order");
        this.stockMovements = List.copyOf(stockMovements);
        this.creditEntry = creditEntry;
        this.containerEntry = containerEntry;
        this.balanceDeltaCentavos = balanceDeltaCentavos;
        this.spentDeltaCentavos = spentDeltaCentavos;
        this.orderCountDelta = orderCountDelta;
    }

    /**
     * Returns the order as it must be saved: COMPLETED, PAID or ON_CREDIT, with
     * {@link Order#getStockUsed()} captured. It keeps the id of the order that was completed.
     *
     * @return the completed order
     */
    @NonNull
    public Order getOrder() {
        return order;
    }

    /**
     * Returns the SALE movements, one per inventory item the recipes use, sorted by item id.
     *
     * @return an unmodifiable list (empty only when the recipes use no stock)
     */
    @NonNull
    public List<StockMovement> getStockMovements() {
        return stockMovements;
    }

    /**
     * Returns the utang charge.
     *
     * @return a CHARGE entry for the order total, already linked to the order id, or null when the
     *         order was not settled on utang
     */
    @Nullable
    public CreditEntry getCreditEntry() {
        return creditEntry;
    }

    /**
     * Returns the gallons lent with the order.
     *
     * @return a LEND entry (borrowed gallons and deposit) linked to the order id, or null when no
     *         gallons were borrowed
     */
    @Nullable
    public ContainerEntry getContainerEntry() {
        return containerEntry;
    }

    /**
     * Returns the change to the customer's utang balance.
     *
     * @return the order total for utang, otherwise 0
     */
    public long getBalanceDeltaCentavos() {
        return balanceDeltaCentavos;
    }

    /**
     * Returns the change to the customer's {@code totalSpent}.
     *
     * @return the order total
     */
    public long getSpentDeltaCentavos() {
        return spentDeltaCentavos;
    }

    /**
     * Returns the change to the customer's {@code orderCount}.
     *
     * @return 1
     */
    public int getOrderCountDelta() {
        return orderCountDelta;
    }

    /**
     * Returns the change to the customer's gallons held.
     *
     * @return the borrowed gallons, 0 when none
     */
    public int getGallonsHeldDelta() {
        return containerEntry == null ? 0 : containerEntry.getGallonsDelta();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CompletionResult)) {
            return false;
        }
        CompletionResult other = (CompletionResult) o;
        return order.equals(other.order) && stockMovements.equals(other.stockMovements)
                && Objects.equals(creditEntry, other.creditEntry)
                && Objects.equals(containerEntry, other.containerEntry)
                && balanceDeltaCentavos == other.balanceDeltaCentavos
                && spentDeltaCentavos == other.spentDeltaCentavos && orderCountDelta == other.orderCountDelta;
    }

    @Override
    public int hashCode() {
        return Objects.hash(order, stockMovements, creditEntry, containerEntry, balanceDeltaCentavos,
                spentDeltaCentavos, orderCountDelta);
    }

    @Override
    public String toString() {
        return "CompletionResult{" + order + ", movements=" + stockMovements.size() + ", credit=" + creditEntry
                + ", containers=" + containerEntry + '}';
    }
}
