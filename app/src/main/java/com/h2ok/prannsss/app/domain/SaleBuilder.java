package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.customer.CustomerChangeException;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.model.StockMovement;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.TreeMap;

/**
 * Turns a cart and a payment into a counter sale: a COMPLETED, PICKUP, WALK_IN {@link Order} with
 * line snapshots priced by {@link PriceCalculator}, the stock it uses, and for utang the credit
 * charge. Pure; nothing is saved. The clock and random source are injected so tests are exact.
 */
public final class SaleBuilder {

    private static final String SALE_NOTE = "Walk-in sale";

    private final PriceCalculator priceCalculator;
    private final StockCalculator stockCalculator;
    private final Clock clock;
    private final Random random;

    /**
     * Creates a builder.
     *
     * @param priceCalculator prices the cart, required
     * @param stockCalculator works out stock used, required
     * @param clock gives the sale time, required
     * @param random makes the pending number and demo references, required
     */
    public SaleBuilder(@NonNull PriceCalculator priceCalculator, @NonNull StockCalculator stockCalculator,
            @NonNull Clock clock, @NonNull Random random) {
        this.priceCalculator = Objects.requireNonNull(priceCalculator, "priceCalculator");
        this.stockCalculator = Objects.requireNonNull(stockCalculator, "stockCalculator");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.random = Objects.requireNonNull(random, "random");
    }

    /**
     * Builds the sale.
     *
     * <p>The order has id {@code Order.NEW_ID} and a pending {@code OFF-} number; the repository
     * assigns the real {@code WR-} number when it can. Prices and names are copied into the lines, so
     * later catalog changes never alter it. Cash and e-wallet sales are PAID; utang is ON_CREDIT
     * with a CHARGE entry. E-wallet sales get a {@link DemoReference}. A customer given with a cash
     * or e-wallet payment is recorded on the order.
     *
     * <p><b>Borrowed gallons</b> ({@link Payment#withBorrowedGallons}): the deposit per gallon from
     * {@code fees} is added to the order total (not a cart line), the order records the gallons and
     * deposit, and the draft carries a LEND {@link ContainerEntry} for the customer, who is required.
     * At most one gallon per refilled container can be borrowed. For utang the credit check and the
     * CHARGE entry use the total with the deposit.
     *
     * @param cart what is sold, required, not empty
     * @param catalog the catalog snapshot, required
     * @param fees the station fees, required (only used for the price breakdown)
     * @param payment how it is paid, required
     * @return the sale
     * @throws IllegalArgumentException if the cart is empty, or more gallons are borrowed than
     *         containers refilled
     * @throws CustomerChangeException CUSTOMER_REQUIRED when gallons are borrowed without a customer
     * @throws NotOfferedException if a line is not currently offered
     * @throws ChangeCalculator.InsufficientCashException if the cash is below the total
     * @throws CreditRefusedException if credit is off or the limit would be exceeded
     */
    @NonNull
    public SaleDraft build(@NonNull Cart cart, @NonNull Catalog catalog, @NonNull Fees fees,
            @NonNull Payment payment) {
        Objects.requireNonNull(cart, "cart");
        Objects.requireNonNull(payment, "payment");
        if (cart.isEmpty()) {
            throw new IllegalArgumentException("cart must not be empty");
        }
        if (cart.lines().size() > Cart.MAX_LINES) {
            throw new IllegalArgumentException("a sale holds at most " + Cart.MAX_LINES + " products");
        }
        List<CartLine> cartLines = cart.lines();
        int borrowed = payment.getBorrowedGallons();
        if (borrowed > 0 && payment.getCustomer() == null) {
            throw new CustomerChangeException(CustomerChangeException.Problem.CUSTOMER_REQUIRED,
                    "Borrowing gallons needs a customer");
        }
        PriceBreakdown price = priceCalculator.price(catalog, fees, cartLines, Fulfilment.PICKUP, borrowed);
        Map<String, Quantity> stock = stockCalculator.stockUsed(catalog, cartLines);
        long total = price.getTotalCentavos();
        Instant now = clock.instant();
        PaymentMethod method = payment.getMethod();
        Customer customer = payment.getCustomer();

        Order.Builder order = new Order.Builder()
                .number(OrderNumber.pendingRandom(random))
                .channel(Channel.WALK_IN)
                .fulfilment(Fulfilment.PICKUP)
                .status(OrderStatus.COMPLETED)
                .paymentMethod(method)
                .lines(toOrderLines(price))
                .subtotalCentavos(price.getSubtotalCentavos())
                .depositCentavos(price.getDepositCentavos())
                .borrowedGallons(borrowed)
                .totalCentavos(total)
                .createdAt(now)
                .completedAt(now)
                .statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, now)))
                .stockUsed(positiveOnly(stock));
        if (customer != null) {
            order.customer(customer.getId(), customer.getName());
        }

        CreditEntry credit = null;
        switch (method) {
            case CASH:
                long cash = Objects.requireNonNull(payment.getCashReceivedCentavos(), "cash");
                long change = ChangeCalculator.change(total, cash);
                order.paymentStatus(PaymentStatus.PAID).cash(cash, change);
                break;
            case GCASH:
            case MAYA:
                order.paymentStatus(PaymentStatus.PAID).paymentRef(DemoReference.generate(method, random));
                break;
            case UTANG:
                CreditCheck check = CreditCheck.evaluate(Objects.requireNonNull(customer, "customer"), total);
                if (!check.isAllowed()) {
                    throw new CreditRefusedException(check);
                }
                order.paymentStatus(PaymentStatus.ON_CREDIT);
                credit = CreditEntry.charge(customer.getId(), total, SALE_NOTE, now);
                break;
            default:
                throw new IllegalArgumentException("Unknown payment method " + method);
        }

        List<StockMovement> movements = new ArrayList<>();
        for (Map.Entry<String, Quantity> e : stock.entrySet()) {
            if (e.getValue().isPositive()) {
                movements.add(StockMovement.sale(e.getKey(), e.getValue(), SALE_NOTE, now));
            }
        }
        ContainerEntry lend = borrowed > 0
                ? ContainerEntry.lend(customer.getId(), borrowed, price.getDepositCentavos(), null, now) : null;
        return new SaleDraft(order.build(), movements, credit, lend);
    }

    private static List<OrderLine> toOrderLines(PriceBreakdown price) {
        List<OrderLine> lines = new ArrayList<>();
        for (PricedLine line : price.getLines()) {
            lines.add(OrderLine.of(line.getKind(), line.getRefId(), line.getName(), line.getCount(),
                    line.getUnitPriceCentavos()));
        }
        return lines;
    }

    private static Map<String, Quantity> positiveOnly(Map<String, Quantity> stock) {
        Map<String, Quantity> out = new TreeMap<>();
        for (Map.Entry<String, Quantity> e : stock.entrySet()) {
            if (e.getValue().isPositive()) {
                out.put(e.getKey(), e.getValue());
            }
        }
        return out;
    }
}
