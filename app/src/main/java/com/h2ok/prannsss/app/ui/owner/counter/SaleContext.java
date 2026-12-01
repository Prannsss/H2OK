package com.h2ok.prannsss.app.ui.owner.counter;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.Cart;
import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Fees;

import java.util.Objects;

/**
 * Everything a payment needs to build the sale: the cart, the catalog it was priced from, the
 * fees and the total.
 */
public final class SaleContext {

    private final Cart cart;
    private final Catalog catalog;
    private final Fees fees;
    private final long totalCentavos;

    /**
     * Creates the context.
     *
     * @param cart the cart being sold, not empty
     * @param catalog the catalog snapshot
     * @param fees the station fees
     * @param totalCentavos the total shown to the customer
     */
    public SaleContext(@NonNull Cart cart, @NonNull Catalog catalog, @NonNull Fees fees,
            long totalCentavos) {
        this.cart = Objects.requireNonNull(cart, "cart");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.fees = Objects.requireNonNull(fees, "fees");
        if (totalCentavos < 0) {
            throw new IllegalArgumentException("total must be >= 0: " + totalCentavos);
        }
        this.totalCentavos = totalCentavos;
    }

    /**
     * Returns how many containers are being refilled; at most that many station gallons can be
     * borrowed with the sale.
     *
     * @return the refilled container count, zero when the cart holds only add-ons
     */
    public int getRefilledContainers() {
        int containers = 0;
        for (CartLine line : cart.lines()) {
            if (line.getKind() == LineKind.REFILL) {
                containers += line.getCount();
            }
        }
        return containers;
    }

    /**
     * Returns the deposit charged for each borrowed gallon.
     *
     * @return centavos, zero or more
     */
    public long getDepositPerGallonCentavos() {
        return fees.getDepositPerGallonCentavos();
    }

    /** Returns the cart. */
    @NonNull
    public Cart getCart() {
        return cart;
    }

    /** Returns the catalog snapshot. */
    @NonNull
    public Catalog getCatalog() {
        return catalog;
    }

    /** Returns the fees. */
    @NonNull
    public Fees getFees() {
        return fees;
    }

    /** Returns the total in centavos. */
    public long getTotalCentavos() {
        return totalCentavos;
    }
}
