package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.Cart;
import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.domain.NotOfferedException;
import com.h2ok.prannsss.app.domain.PriceBreakdown;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.Fees;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Prices an {@link OrderDraft} with {@link PriceCalculator}: refill prices, delivery or fetch fee per
 * container, and the deposit per borrowed gallon. Pure and stateless apart from the injected
 * calculator.
 */
public final class OrderDraftPricer {

    /** A size holds a "gallon" when it is at least this many milliliters (a 5-gallon is 18,900). */
    static final long GALLON_MIN_MILLILITERS = 18_000L;

    private final PriceCalculator calculator;

    /**
     * Creates a pricer.
     *
     * @param calculator prices cart lines, required
     */
    public OrderDraftPricer(@NonNull PriceCalculator calculator) {
        this.calculator = Objects.requireNonNull(calculator, "calculator");
    }

    /**
     * Prices the draft at the catalog's current prices. The draft's fulfilment decides the fee; the
     * address, slot and payment method are not checked here.
     *
     * @param draft the draft, required
     * @param catalog the catalog snapshot, required
     * @param fees the delivery, fetch and deposit amounts, required
     * @return the breakdown (lines, subtotal, delivery fee, fetch fee, deposit, total)
     * @throws OrderDraftException EMPTY, TOO_MANY_LINES, MISSING_WATER_TYPE or BORROW_EXCEEDS_GALLONS
     * @throws NotOfferedException if a size and water type pair, or an add-on, is not offered
     */
    @NonNull
    public PriceBreakdown price(@NonNull OrderDraft draft, @NonNull Catalog catalog, @NonNull Fees fees) {
        Objects.requireNonNull(draft, "draft");
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(fees, "fees");
        if (draft.isEmpty()) {
            throw new OrderDraftException(OrderDraftException.Reason.EMPTY, "Add at least one item");
        }
        if (draft.lineCount() > Cart.MAX_LINES) {
            throw new OrderDraftException(OrderDraftException.Reason.TOO_MANY_LINES,
                    "An order holds at most " + Cart.MAX_LINES + " different products");
        }
        List<CartLine> lines = draft.toCartLines();
        // Price once without borrowing so a product that is not offered is reported first.
        calculator.price(catalog, fees, lines, draft.getFulfilment(), 0);
        int gallons = gallonContainerCount(draft, catalog);
        if (draft.getBorrowedGallons() > gallons) {
            throw new OrderDraftException(OrderDraftException.Reason.BORROW_EXCEEDS_GALLONS,
                    "You can borrow at most " + gallons + " gallon(s) for this order");
        }
        return calculator.price(catalog, fees, lines, draft.getFulfilment(), draft.getBorrowedGallons());
    }

    /**
     * Prices the draft for a running total such as {@code Next · ₱70}.
     *
     * @param draft the draft, required
     * @param catalog the catalog snapshot, required
     * @param fees the fees, required
     * @return the breakdown, or null when the draft is empty
     * @throws OrderDraftException TOO_MANY_LINES, MISSING_WATER_TYPE or BORROW_EXCEEDS_GALLONS
     * @throws NotOfferedException if a product is not offered
     */
    @Nullable
    public PriceBreakdown quote(@NonNull OrderDraft draft, @NonNull Catalog catalog, @NonNull Fees fees) {
        return draft.isEmpty() ? null : price(draft, catalog, fees);
    }

    /**
     * Counts the 5-gallon containers in the draft: the containers whose size holds at least
     * 18 liters. This is the most gallons the buyer may borrow.
     *
     * @param draft the draft, required
     * @param catalog the catalog snapshot, required
     * @return zero or more
     */
    public static int gallonContainerCount(@NonNull OrderDraft draft, @NonNull Catalog catalog) {
        Objects.requireNonNull(draft, "draft");
        Objects.requireNonNull(catalog, "catalog");
        int count = 0;
        for (Map.Entry<String, Integer> e : draft.getSizeQuantities().entrySet()) {
            boolean gallon = catalog.findSize(e.getKey()).map(ContainerSize::getLiters)
                    .map(liters -> liters.getMilli() >= GALLON_MIN_MILLILITERS).orElse(false);
            if (gallon) {
                count = Math.addExact(count, e.getValue());
            }
        }
        return count;
    }
}
