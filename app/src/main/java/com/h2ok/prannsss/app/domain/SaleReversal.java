package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.VoidReason;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Works out everything a void changes. It reverses exactly the stock recorded on the order
 * ({@link Order#getStockUsed()}), not whatever the recipes say now, and for an utang sale reverses
 * the charge with a negative ADJUST. For an app order that borrowed gallons it also undoes the lend
 * with a RETURN entry. Pure and stateless.
 */
public final class SaleReversal {

    /** Everything a void writes. Immutable. */
    public static final class Reversal {

        private final Order voidedOrder;
        private final List<StockMovement> stockMovements;
        private final CreditEntry creditEntry;
        private final ContainerEntry containerEntry;

        private Reversal(Order voidedOrder, List<StockMovement> stockMovements, CreditEntry creditEntry,
                ContainerEntry containerEntry) {
            this.voidedOrder = voidedOrder;
            this.stockMovements = List.copyOf(stockMovements);
            this.creditEntry = creditEntry;
            this.containerEntry = containerEntry;
        }

        /**
         * Returns the order as it must be saved after the void.
         *
         * @return the VOIDED order
         */
        @NonNull
        public Order getVoidedOrder() {
            return voidedOrder;
        }

        /**
         * Returns one VOID_REVERSAL movement per item the sale had deducted.
         *
         * @return an unmodifiable list, sorted by item id
         */
        @NonNull
        public List<StockMovement> getStockMovements() {
            return stockMovements;
        }

        /**
         * Returns the utang reversal.
         *
         * @return an ADJUST entry with the negative of the charge and the order id, or null when the
         *         sale was not on utang
         */
        @Nullable
        public CreditEntry getCreditEntry() {
            return creditEntry;
        }

        /**
         * Returns the undo of a gallon lend.
         *
         * @return a RETURN entry for the gallons the order borrowed, with the deposit refunded and the
         *         order id, or null when the order borrowed none (always null for walk-in sales)
         */
        @Nullable
        public ContainerEntry getContainerEntry() {
            return containerEntry;
        }
    }

    /** Creates the calculator. */
    public SaleReversal() {
        // stateless
    }

    /**
     * Computes a void.
     *
     * @param order the order to void, required, must be COMPLETED
     * @param reason why, required
     * @param note a note, required for {@link VoidReason#OTHER}, otherwise optional
     * @param at when, required
     * @return the voided order, the stock to put back, the utang to take off and the gallons to take back
     * @throws IllegalStateException if the order is not COMPLETED
     * @throws IllegalArgumentException if the reason needs a note and none was given
     */
    @NonNull
    public Reversal reverse(@NonNull Order order, @NonNull VoidReason reason, @Nullable String note,
            @NonNull Instant at) {
        Objects.requireNonNull(order, "order");
        Order voided = order.voided(reason, note, at);
        String stockNote = "Void " + order.getNumber().getValue();
        List<StockMovement> movements = new ArrayList<>();
        for (Map.Entry<String, Quantity> e : order.getStockUsed().entrySet()) {
            movements.add(StockMovement.voidReversal(e.getKey(), e.getValue(), stockNote, at));
        }
        CreditEntry credit = null;
        if (order.getPaymentStatus() == PaymentStatus.ON_CREDIT) {
            credit = CreditEntry.adjust(Objects.requireNonNull(order.getCustomerId(), "customerId"),
                    Math.negateExact(order.getTotalCentavos()), order.getId(), stockNote + ": " + reason, at);
        }
        ContainerEntry containerEntry = null;
        if (order.getBorrowedGallons() > 0) {
            containerEntry = ContainerEntry.returned(Objects.requireNonNull(order.getCustomerId(), "customerId"),
                    order.getBorrowedGallons(), order.getDepositCentavos(), order.getId(), at);
        }
        return new Reversal(voided, movements, credit, containerEntry);
    }
}
