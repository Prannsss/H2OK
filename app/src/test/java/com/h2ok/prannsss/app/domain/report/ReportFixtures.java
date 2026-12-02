package com.h2ok.prannsss.app.domain.report;

import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.model.VoidReason;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Test helper: orders, items and ledger entries for the report tests. Times are given in Manila. */
final class ReportFixtures {

    static final OrderLine REFILL = OrderLine.of(LineKind.REFILL, "round5_purified", "Round 5 gal Purified", 1,
            2_500L);
    static final OrderLine CAP = OrderLine.of(LineKind.ADDON, "cap", "Cap", 1, 1_000L);

    private ReportFixtures() {
    }

    /** A Manila wall-clock time such as {@code 2026-12-01T09:30} as an instant. */
    static Instant manila(String localDateTime) {
        return LocalDateTime.parse(localDateTime).atZone(ReportRange.ZONE).toInstant();
    }

    static OrderLine refill(int qty) {
        return OrderLine.of(LineKind.REFILL, "round5_purified", "Round 5 gal Purified", qty, 2_500L);
    }

    static OrderLine cap(int qty) {
        return OrderLine.of(LineKind.ADDON, "cap", "Cap", qty, 1_000L);
    }

    /** A completed walk-in cash sale at the given Manila time with the given lines. */
    static Order walkIn(String id, String at, OrderLine... lines) {
        return order(id, Channel.WALK_IN, Fulfilment.PICKUP, OrderStatus.COMPLETED, PaymentStatus.PAID,
                PaymentMethod.CASH, manila(at), manila(at), 0L, 0L, 0L, lines);
    }

    /** A completed walk-in sale paid with a method (UTANG goes on credit for customer c1). */
    static Order walkIn(String id, String at, PaymentMethod method, OrderLine... lines) {
        PaymentStatus payment = method == PaymentMethod.UTANG ? PaymentStatus.ON_CREDIT : PaymentStatus.PAID;
        return order(id, Channel.WALK_IN, Fulfilment.PICKUP, OrderStatus.COMPLETED, payment, method,
                manila(at), manila(at), 0L, 0L, 0L, lines);
    }

    /**
     * Builds any order. Non-pickup app orders get an address and a slot one hour after creation. A
     * {@code completedAt} of null leaves the field empty (an older order).
     */
    static Order order(String id, Channel channel, Fulfilment fulfilment, OrderStatus status,
            PaymentStatus payment, PaymentMethod method, Instant createdAt, Instant completedAt,
            long deliveryFee, long fetchFee, long deposit, OrderLine... lines) {
        long subtotal = 0L;
        for (OrderLine line : lines) {
            subtotal += line.getLineTotalCentavos();
        }
        Order.Builder b = new Order.Builder()
                .id(id)
                .number(OrderNumber.assigned(Math.abs(id.hashCode() % 9000) + 1))
                .channel(channel)
                .fulfilment(fulfilment)
                .status(status)
                .paymentStatus(payment)
                .paymentMethod(method)
                .lines(List.of(lines))
                .subtotalCentavos(subtotal)
                .deliveryFeeCentavos(deliveryFee)
                .fetchFeeCentavos(fetchFee)
                .depositCentavos(deposit)
                .borrowedGallons(deposit > 0 ? 1 : 0)
                .totalCentavos(subtotal + deliveryFee + fetchFee + deposit)
                .createdAt(createdAt)
                .completedAt(completedAt);
        if (method.isDemo()) {
            b.paymentRef("DEMO-1234");
        }
        List<StatusChange> history = new ArrayList<>();
        if (completedAt != null) {
            history.add(new StatusChange(OrderStatus.COMPLETED, completedAt));
        }
        b.statusHistory(history);
        if (channel == Channel.WALK_IN) {
            if (method == PaymentMethod.UTANG || deposit > 0) {
                b.customer("c1", "Ana Reyes");
            }
        } else {
            b.buyerUid("buyer1").customer("c1", "Ana Reyes");
            if (channel == Channel.SCHEDULE) {
                b.scheduleId("s1");
            }
            if (fulfilment != Fulfilment.PICKUP) {
                b.deliveryAddress(Address.builder().id("a1").line("12 Rizal St").barangay("San Jose")
                        .city("Antipolo").landmark("Blue gate").isDefault(true).build());
                b.slot(createdAt.plus(Duration.ofHours(1)), createdAt.plus(Duration.ofHours(3)));
            }
        }
        return b.build();
    }

    /** A completed app order (delivery, cash) completed at the given Manila time. */
    static Order appDelivery(String id, String completedAt, OrderLine... lines) {
        Instant at = manila(completedAt);
        return order(id, Channel.APP, Fulfilment.DELIVERY, OrderStatus.COMPLETED, PaymentStatus.PAID,
                PaymentMethod.CASH, at.minus(Duration.ofHours(3)), at, 2_000L, 0L, 0L, lines);
    }

    /** Voids a completed order at the given Manila time. */
    static Order voided(Order completed, String at) {
        return completed.voided(VoidReason.WRONG_ITEM, null, manila(at));
    }

    static InventoryItem item(String id, String name, long onHand, long reorderLevel) {
        return InventoryItem.of(id, name, QuantityUnit.PIECES, Quantity.ofUnits(onHand),
                Quantity.ofUnits(reorderLevel), null);
    }

    /** A utang payment of the given pesos at the given Manila time. */
    static CreditEntry payment(String id, long pesos, PaymentMethod method, String at) {
        return CreditEntry.payment("c1", pesos * 100L, method, method != null && method.isDemo() ? "DEMO-1" : null,
                null, manila(at)).withId(id);
    }
}
