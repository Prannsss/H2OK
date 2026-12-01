package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.CreditCheck;
import com.h2ok.prannsss.app.domain.DemoReference;
import com.h2ok.prannsss.app.domain.NotOfferedException;
import com.h2ok.prannsss.app.domain.PriceBreakdown;
import com.h2ok.prannsss.app.domain.PricedLine;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.order.OrderDraftException;
import com.h2ok.prannsss.app.domain.order.OrderDraftPricer;
import com.h2ok.prannsss.app.domain.order.SlotOption;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Turns one {@link OccurrenceToCreate} into the PENDING {@link Order} the schedule should create.
 * The scheduled twin of {@code OrderPlacementBuilder}. Pure; nothing is saved. The clock and random
 * source are injected so tests are exact.
 *
 * <p>The order has the fixed id {@code sched_{scheduleId}_{yyyyMMdd}}, channel SCHEDULE with its
 * schedule id, status PENDING with a one-entry history, a pending {@code OFF-} number (the
 * repository assigns the real {@code WR-} number in its transaction), lines priced at <em>today's</em>
 * catalog, fees from the station settings, no deposit, the schedule's address, and the schedule's
 * window on the occurrence's date. Payment: CASH is UNPAID; UTANG is UNPAID (charged when the owner
 * completes it) if {@link CreditCheck} allows it, otherwise the order falls back to CASH and
 * {@link ScheduledOrderResult#isPaymentFellBack()} is true (decision D2); GCASH and MAYA are PROCESSING
 * (the demo payment is held, not yet taken) with a fresh {@link DemoReference} (decision D1): it goes
 * through, PAID, only when the owner completes the order, and is released (REFUNDED) if the order is
 * cancelled or declined.
 *
 * <p>It does not re-check station hours or the lead time: {@link OccurrencePlanner} decides that
 * an occurrence is worth creating.
 */
public final class ScheduleOrderBuilder {

    private final OrderDraftPricer pricer;
    private final Clock clock;
    private final Random random;

    /**
     * Creates a builder.
     *
     * @param pricer prices the occurrence, required
     * @param clock gives the creation time, required
     * @param random makes the pending number and the demo reference, required
     */
    public ScheduleOrderBuilder(@NonNull OrderDraftPricer pricer, @NonNull Clock clock, @NonNull Random random) {
        this.pricer = Objects.requireNonNull(pricer, "pricer");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.random = Objects.requireNonNull(random, "random");
    }

    /**
     * Builds the order for an occurrence.
     *
     * @param occurrence the schedule and date, required
     * @param catalog today's catalog, required
     * @param settings the station settings (fees), required
     * @param customer the buyer's customer record; its id must be the schedule's customer id; it
     *        supplies the credit check and the name snapshot, required
     * @return the order and its notice
     * @throws IllegalArgumentException if the customer is not the schedule's customer
     * @throws NotOfferedException if an item is no longer offered
     * @throws OrderDraftException if the items cannot be priced (cannot happen for a valid schedule)
     */
    @NonNull
    public ScheduledOrderResult build(@NonNull OccurrenceToCreate occurrence, @NonNull Catalog catalog,
            @NonNull StationSettings settings, @NonNull Customer customer) {
        Objects.requireNonNull(occurrence, "occurrence");
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(customer, "customer");
        Schedule schedule = occurrence.getSchedule();
        if (!customer.getId().equals(schedule.getCustomerId())) {
            throw new IllegalArgumentException("The customer record does not belong to the schedule");
        }
        PriceBreakdown price = pricer.price(schedule.toOrderDraft(occurrence.getDate()), catalog,
                Fees.from(settings));
        long total = price.getTotalCentavos();
        PaymentMethod method = schedule.getPaymentMethod();
        boolean fellBack = method == PaymentMethod.UTANG && !CreditCheck.evaluate(customer, total).isAllowed();
        if (fellBack) {
            method = PaymentMethod.CASH;
        }
        SlotOption slot = SlotOption.of(occurrence.getDate(), schedule.getSlot());
        Instant now = clock.instant();
        Order.Builder order = new Order.Builder()
                .id(occurrence.getOrderId())
                .number(OrderNumber.pendingRandom(random))
                .channel(Channel.SCHEDULE)
                .scheduleId(schedule.getId())
                .fulfilment(schedule.getFulfilment())
                .status(OrderStatus.PENDING)
                .paymentMethod(method)
                .lines(toOrderLines(price))
                .subtotalCentavos(price.getSubtotalCentavos())
                .deliveryFeeCentavos(price.getDeliveryFeeCentavos())
                .fetchFeeCentavos(price.getFetchFeeCentavos())
                .depositCentavos(0L)
                .borrowedGallons(0)
                .totalCentavos(total)
                .buyerUid(schedule.getBuyerUid())
                .customer(customer.getId(), customer.getName())
                .createdAt(now)
                .statusHistory(List.of(new StatusChange(OrderStatus.PENDING, now)))
                .deliveryAddress(schedule.getAddress())
                .slot(slot.getStart(), slot.getEnd());
        if (method.isDemo()) {
            order.paymentStatus(PaymentStatus.PROCESSING).paymentRef(DemoReference.generate(method, random));
        } else {
            order.paymentStatus(PaymentStatus.UNPAID);
        }
        return new ScheduledOrderResult(order.build(), fellBack);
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
