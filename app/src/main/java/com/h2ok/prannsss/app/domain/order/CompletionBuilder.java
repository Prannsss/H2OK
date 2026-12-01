package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.ChangeCalculator;
import com.h2ok.prannsss.app.domain.CreditCheck;
import com.h2ok.prannsss.app.domain.CreditRefusedException;
import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.Recipe;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.Settlement;
import com.h2ok.prannsss.app.domain.model.StockMovement;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Completes an app order: settles the payment and works out everything that must be written with
 * it (decision D1: stock is deducted at completion, like a counter sale). Pure; nothing is saved.
 *
 * <p>Stock comes from the recipes in the {@link Catalog}, including inactive items, captured into the order's
 * {@code stockUsed} so a later void puts back exactly that. The deposit and gallons lent are taken
 * from the order's own snapshot ({@link Order#getDepositCentavos()},
 * {@link Order#getBorrowedGallons()}), so later changes to the station's deposit never alter it.
 */
public final class CompletionBuilder {

    private static final String NOTE_PREFIX = "Order ";

    private final Clock clock;

    /**
     * Creates a builder.
     *
     * @param stockCalculator kept for injection compatibility; recipes are read directly so inactive items count, required
     * @param clock gives the completion time, required
     */
    public CompletionBuilder(@NonNull StockCalculator stockCalculator, @NonNull Clock clock) {
        Objects.requireNonNull(stockCalculator, "stockCalculator");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Completes an order.
     *
     * @param order the app order, saved (real id), OUT_FOR_DELIVERY or READY_FOR_PICKUP, required
     * @param catalog the catalog snapshot with the recipes, required
     * @param customer the order's customer as last read (for the utang check), required
     * @param settlement how the payment is settled, required
     * @return the completed order and every side effect
     * @throws IllegalStateException if the order cannot be completed now
     * @throws IllegalArgumentException if the customer is not the order's, or the settlement does not
     *         fit the order's payment
     * @throws ChangeCalculator.InsufficientCashException if the cash given is below the total (see
     *         {@link Settlement#cash(Long)})
     * @throws CreditRefusedException if utang is chosen and credit is off or the limit would be
     *         exceeded
     */
    @NonNull
    public CompletionResult build(@NonNull Order order, @NonNull Catalog catalog, @NonNull Customer customer,
            @NonNull Settlement settlement) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(customer, "customer");
        Objects.requireNonNull(settlement, "settlement");
        if (order.getId().equals(Order.NEW_ID)) {
            throw new IllegalArgumentException("The order must be saved before it is completed");
        }
        if (!customer.getId().equals(order.getCustomerId())) {
            throw new IllegalArgumentException("The customer " + customer.getId() + " is not the order's customer");
        }
        Instant now = clock.instant();
        boolean utang = settlement.getKind() == Settlement.Kind.UTANG;
        if (utang) {
            CreditCheck check = CreditCheck.evaluate(customer, order.getTotalCentavos());
            if (!check.isAllowed()) {
                throw new CreditRefusedException(check);
            }
        }
        Order settled = order.completed(settlement, now);
        Map<String, Quantity> stock = stockFor(order, catalog);
        Order completed = settled.toBuilder().stockUsed(stock).build();

        String note = NOTE_PREFIX + order.getNumber().getValue();
        List<StockMovement> movements = new ArrayList<>();
        for (Map.Entry<String, Quantity> e : stock.entrySet()) {
            movements.add(StockMovement.sale(e.getKey(), e.getValue(), note, now));
        }
        CreditEntry credit = utang
                ? CreditEntry.charge(customer.getId(), order.getTotalCentavos(), note, now)
                        .withOrderId(order.getId())
                : null;
        ContainerEntry lend = order.getBorrowedGallons() > 0
                ? ContainerEntry.lend(customer.getId(), order.getBorrowedGallons(), order.getDepositCentavos(),
                        order.getId(), now)
                : null;
        return new CompletionResult(completed, movements, credit, lend, utang ? order.getTotalCentavos() : 0L,
                order.getTotalCentavos(), 1);
    }

    /**
     * Sums the recipes of the order's lines. Inactive sizes, water types, prices and add-ons still
     * count (the owner may switch a product off after the buyer ordered it, and "disable, never
     * delete" keeps its recipe). A line whose item no longer exists in the catalog at all deducts
     * nothing; it never throws.
     */
    private static Map<String, Quantity> stockFor(Order order, Catalog catalog) {
        Map<String, Quantity> used = new TreeMap<>();
        for (OrderLine line : order.getLines()) {
            Recipe recipe = recipeOf(line, catalog);
            if (recipe == null) {
                continue;
            }
            for (Map.Entry<String, Quantity> e : recipe.times(line.getQty()).getItems().entrySet()) {
                if (e.getValue().isPositive()) {
                    used.merge(e.getKey(), e.getValue(), Quantity::plus);
                }
            }
        }
        return used;
    }

    private static Recipe recipeOf(OrderLine line, Catalog catalog) {
        if (line.getKind() == LineKind.REFILL) {
            return catalog.allPrices().stream().filter(p -> p.getId().equals(line.getRefId()))
                    .map(RefillPrice::getRecipe).findFirst().orElse(null);
        }
        return catalog.allAddons().stream().filter(a -> a.getId().equals(line.getRefId()))
                .map(AddonProduct::getRecipe).findFirst().orElse(null);
    }
}
