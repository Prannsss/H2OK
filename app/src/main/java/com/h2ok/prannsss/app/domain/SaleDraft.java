package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.StockMovement;

import java.util.List;
import java.util.Objects;

/**
 * Everything one counter sale writes, built by {@link SaleBuilder}: the order, the stock
 * movements and, for utang, the credit charge. Pass the three parts to
 * {@code OrderRepository.recordSale}. Immutable.
 */
public final class SaleDraft {

    private final Order order;
    private final List<StockMovement> stockMovements;
    private final CreditEntry creditEntry;
    private final ContainerEntry containerEntry;

    SaleDraft(Order order, List<StockMovement> stockMovements, CreditEntry creditEntry) {
        this(order, stockMovements, creditEntry, null);
    }

    SaleDraft(Order order, List<StockMovement> stockMovements, CreditEntry creditEntry,
            ContainerEntry containerEntry) {
        this.order = Objects.requireNonNull(order, "order");
        this.stockMovements = List.copyOf(stockMovements);
        this.creditEntry = creditEntry;
        this.containerEntry = containerEntry;
    }

    /**
     * Returns the order to save: id {@code Order.NEW_ID} and a pending {@code OFF-} number that the
     * repository replaces with a real one when it can.
     *
     * @return the order
     */
    @NonNull
    public Order getOrder() {
        return order;
    }

    /**
     * Returns one SALE movement per inventory item the sale uses.
     *
     * @return an unmodifiable list, sorted by item id
     */
    @NonNull
    public List<StockMovement> getStockMovements() {
        return stockMovements;
    }

    /**
     * Returns the utang charge.
     *
     * @return the CHARGE entry (no order id yet), or null when the sale is not on utang
     */
    @Nullable
    public CreditEntry getCreditEntry() {
        return creditEntry;
    }

    /**
     * Returns the LEND entry for gallons borrowed with this sale.
     *
     * @return the entry (without order id, which the repository adds after saving), or null
     */
    @Nullable
    public ContainerEntry getContainerEntry() {
        return containerEntry;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SaleDraft)) {
            return false;
        }
        SaleDraft other = (SaleDraft) o;
        return order.equals(other.order) && stockMovements.equals(other.stockMovements)
                && Objects.equals(creditEntry, other.creditEntry)
                && Objects.equals(containerEntry, other.containerEntry);
    }

    @Override
    public int hashCode() {
        return Objects.hash(order, stockMovements, creditEntry, containerEntry);
    }

    @Override
    public String toString() {
        return "SaleDraft{" + order + ", movements=" + stockMovements.size() + ", credit=" + creditEntry
                + (containerEntry == null ? "" : ", lend=" + containerEntry.getQty()) + '}';
    }
}
