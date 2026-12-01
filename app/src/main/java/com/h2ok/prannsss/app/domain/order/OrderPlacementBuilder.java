package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.CreditCheck;
import com.h2ok.prannsss.app.domain.CreditRefusedException;
import com.h2ok.prannsss.app.domain.DemoReference;
import com.h2ok.prannsss.app.domain.NotOfferedException;
import com.h2ok.prannsss.app.domain.PriceBreakdown;
import com.h2ok.prannsss.app.domain.PricedLine;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Turns the buyer's {@link OrderDraft} into a PENDING app {@link Order} ready for
 * {@code OrderRepository.placeOrder}: the app-side twin of {@code SaleBuilder}. Pure; nothing is
 * saved. The clock and random source are injected so tests are exact.
 *
 * <p>The order has id {@code Order.NEW_ID}, channel APP, status PENDING with a one-entry history, a
 * pending {@code OFF-} number (the repository assigns the real {@code WR-} number in its
 * transaction), line snapshots at today's prices, the fees, deposit and total from the price
 * breakdown, the buyer's uid, the customer snapshot, and the address and slot. Cash and utang orders
 * are UNPAID (utang is charged when the owner completes the order); GCash and Maya orders are PROCESSING
 * (the demo payment is held, not yet taken) with a {@link DemoReference}, so call this only after the demo
 * payment sheet succeeded; the payment goes through (PAID) when the owner completes the order and is
 * released (REFUNDED) if it is cancelled or declined.
 */
public final class OrderPlacementBuilder {

    private final OrderDraftPricer pricer;
    private final Clock clock;
    private final Random random;

    /**
     * Creates a builder.
     *
     * @param pricer prices the draft, required
     * @param clock gives the order time, required
     * @param random makes the pending number and the demo reference, required
     */
    public OrderPlacementBuilder(@NonNull OrderDraftPricer pricer, @NonNull Clock clock,
            @NonNull Random random) {
        this.pricer = Objects.requireNonNull(pricer, "pricer");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.random = Objects.requireNonNull(random, "random");
    }

    /**
     * Builds the order after checking every rule, in this order: the draft prices (not empty, at
     * most {@code Cart.MAX_LINES} products, everything offered, borrowed gallons within the
     * 5-gallon containers); delivery and fetch and refill have an address, then a slot; the slot
     * (if any) is bookable now; utang is allowed by {@code CreditCheck}.
     *
     * @param draft what the buyer chose, required
     * @param catalog the catalog snapshot, required
     * @param settings the station settings (fees, hours and slots), required
     * @param customer the buyer's customer record ({@code customers/{uid}}), required; supplies the
     *        credit check and the name snapshot
     * @param buyer the buyer's profile, required; its uid must equal the customer's id
     * @return the order to place
     * @throws OrderDraftException EMPTY, TOO_MANY_LINES, MISSING_WATER_TYPE, BORROW_EXCEEDS_GALLONS,
     *         MISSING_ADDRESS, MISSING_SLOT, SLOT_UNAVAILABLE or CUSTOMER_MISMATCH
     * @throws NotOfferedException if a product is not offered
     * @throws CreditRefusedException if the method is UTANG and credit is off or the limit would be
     *         exceeded
     */
    @NonNull
    public Order build(@NonNull OrderDraft draft, @NonNull Catalog catalog, @NonNull StationSettings settings,
            @NonNull Customer customer, @NonNull UserProfile buyer) {
        Objects.requireNonNull(draft, "draft");
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(customer, "customer");
        Objects.requireNonNull(buyer, "buyer");
        if (!customer.getId().equals(buyer.getUid())) {
            throw new OrderDraftException(OrderDraftException.Reason.CUSTOMER_MISMATCH,
                    "The customer record does not belong to the buyer");
        }
        Fees fees = Fees.from(settings);
        PriceBreakdown price = pricer.price(draft, catalog, fees);
        Fulfilment fulfilment = draft.getFulfilment();
        boolean needsAddress = fulfilment != Fulfilment.PICKUP;
        if (needsAddress && draft.getAddress() == null) {
            throw new OrderDraftException(OrderDraftException.Reason.MISSING_ADDRESS,
                    "Choose a delivery address");
        }
        if (needsAddress && draft.getSlot() == null) {
            throw new OrderDraftException(OrderDraftException.Reason.MISSING_SLOT, "Choose a time slot");
        }
        Instant now = clock.instant();
        SlotOption slot = draft.getSlot();
        if (slot != null) {
            SlotRules.Availability availability = SlotRules.availability(settings, slot, now);
            if (availability != SlotRules.Availability.AVAILABLE) {
                throw new OrderDraftException(OrderDraftException.Reason.SLOT_UNAVAILABLE,
                        "The time slot " + slot + " cannot be booked: " + availability);
            }
        }

        long total = price.getTotalCentavos();
        PaymentMethod method = draft.getPaymentMethod();
        Order.Builder order = new Order.Builder()
                .number(OrderNumber.pendingRandom(random))
                .channel(Channel.APP)
                .fulfilment(fulfilment)
                .status(OrderStatus.PENDING)
                .paymentMethod(method)
                .lines(toOrderLines(price))
                .subtotalCentavos(price.getSubtotalCentavos())
                .deliveryFeeCentavos(price.getDeliveryFeeCentavos())
                .fetchFeeCentavos(price.getFetchFeeCentavos())
                .depositCentavos(price.getDepositCentavos())
                .borrowedGallons(price.getBorrowedGallons())
                .totalCentavos(total)
                .buyerUid(buyer.getUid())
                .customer(customer.getId(), customer.getName())
                .createdAt(now)
                .statusHistory(List.of(new StatusChange(OrderStatus.PENDING, now)));
        if (needsAddress) {
            order.deliveryAddress(draft.getAddress());
        }
        if (slot != null) {
            order.slot(slot.getStart(), slot.getEnd());
        }
        switch (method) {
            case CASH:
                order.paymentStatus(PaymentStatus.UNPAID);
                break;
            case GCASH:
            case MAYA:
                order.paymentStatus(PaymentStatus.PROCESSING).paymentRef(DemoReference.generate(method, random));
                break;
            case UTANG:
                CreditCheck check = CreditCheck.evaluate(customer, total);
                if (!check.isAllowed()) {
                    throw new CreditRefusedException(check);
                }
                order.paymentStatus(PaymentStatus.UNPAID);
                break;
            default:
                throw new IllegalArgumentException("Unknown payment method " + method);
        }
        return order.build();
    }

    private static List<OrderLine> toOrderLines(PriceBreakdown price) {
        List<OrderLine> lines = new ArrayList<>();
        for (PricedLine line : price.getLines()) {
            lines.add(OrderLine.of(line.getKind(), line.getRefId(), line.getName(), line.getCount(),
                    line.getUnitPriceCentavos()));
        }
        return lines;
    }
}
