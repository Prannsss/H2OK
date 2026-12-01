package com.h2ok.prannsss.app.ui.owner.dashboard;

import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Channel;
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
import com.h2ok.prannsss.app.domain.report.ReportRange;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/** Orders and inventory items for the Dashboard tests and previews. Times are given in Manila. */
public final class DashboardFixtures {

    /** 1 December 2026, 10:30 in Manila. */
    public static final Instant NOW = manila("2026-12-01T10:30");

    private static final long REFILL_PRICE = 2_500L;
    private static final long DELIVERY_FEE = 2_000L;
    private static int sequence = 0;

    private DashboardFixtures() {
    }

    /** A Manila wall-clock time such as {@code 2026-12-01T09:30} as an instant. */
    public static Instant manila(String localDateTime) {
        return LocalDateTime.parse(localDateTime).atZone(ReportRange.ZONE).toInstant();
    }

    private static OrderLine refill(int qty) {
        return OrderLine.of(LineKind.REFILL, "round5_purified", "Round 5 gal Purified", qty, REFILL_PRICE);
    }

    private static OrderNumber nextNumber() {
        sequence++;
        return OrderNumber.assigned(sequence);
    }

    /** A completed walk-in cash sale of {@code qty} refills at the given Manila time. */
    public static Order walkIn(String id, String at, int qty) {
        Instant time = manila(at);
        return new Order.Builder().id(id).number(nextNumber()).channel(Channel.WALK_IN)
                .fulfilment(Fulfilment.PICKUP).status(OrderStatus.COMPLETED).paymentStatus(PaymentStatus.PAID)
                .paymentMethod(PaymentMethod.CASH).lines(List.of(refill(qty)))
                .subtotalCentavos(REFILL_PRICE * qty).totalCentavos(REFILL_PRICE * qty)
                .createdAt(time).completedAt(time)
                .statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, time))).build();
    }

    /** A completed delivery order from the app, cash, completed at the given Manila time. */
    public static Order deliveredApp(String id, String at, int qty) {
        Instant time = manila(at);
        return appOrder(id, OrderStatus.COMPLETED, PaymentStatus.PAID, Fulfilment.DELIVERY, "08:00", qty,
                "Ana Reyes", "Blue gate").toBuilder().completedAt(time)
                .statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, time))).build();
    }

    /**
     * An app order created at 07:00 on 1 December. Delivery orders get an address with the landmark
     * and a two hour slot starting at {@code slotStart} (Manila, such as {@code 14:00}).
     */
    public static Order appOrder(String id, OrderStatus status, PaymentStatus payment, Fulfilment fulfilment,
            String slotStart, int qty, String customerName, String landmark) {
        Instant created = manila("2026-12-01T07:00");
        long fee = fulfilment == Fulfilment.DELIVERY ? DELIVERY_FEE : 0L;
        Order.Builder b = new Order.Builder().id(id).number(nextNumber()).channel(Channel.APP)
                .fulfilment(fulfilment).status(status).paymentStatus(payment).paymentMethod(PaymentMethod.CASH)
                .lines(List.of(refill(qty))).subtotalCentavos(REFILL_PRICE * qty).deliveryFeeCentavos(fee)
                .totalCentavos(REFILL_PRICE * qty + fee).createdAt(created).buyerUid("buyer1")
                .customer("c1", customerName)
                .statusHistory(List.of(new StatusChange(status, created)));
        if (fulfilment != Fulfilment.PICKUP) {
            b.deliveryAddress(Address.builder().id("a1").line("12 Rizal St").barangay("San Jose")
                    .city("Antipolo").landmark(landmark).isDefault(true).build());
        }
        if (slotStart != null) {
            Instant start = manila("2026-12-01T" + slotStart);
            b.slot(start, start.plusSeconds(7_200L));
        }
        return b.build();
    }

    /** A busy day: sales since 7 AM, two new orders, one out, three delivery slots and unpaid cash. */
    public static List<Order> busyDay() {
        return List.of(
                walkIn("w1", "2026-12-01T07:10", 2),
                walkIn("w2", "2026-12-01T08:20", 3),
                walkIn("w3", "2026-12-01T09:05", 5),
                walkIn("w4", "2026-12-01T09:40", 4),
                walkIn("w5", "2026-12-01T10:15", 2),
                deliveredApp("d1", "2026-12-01T09:50", 2),
                appOrder("new1", OrderStatus.PENDING, PaymentStatus.UNPAID, Fulfilment.DELIVERY, "13:00", 2,
                        "Maria Santos", "Near the chapel"),
                appOrder("new2", OrderStatus.PENDING, PaymentStatus.UNPAID, Fulfilment.PICKUP, null, 1,
                        "Jun Cruz", null),
                appOrder("out1", OrderStatus.OUT_FOR_DELIVERY, PaymentStatus.UNPAID, Fulfilment.DELIVERY, "11:00",
                        3, "Ana Reyes", "Blue gate"),
                appOrder("acc1", OrderStatus.ACCEPTED, PaymentStatus.UNPAID, Fulfilment.DELIVERY, "15:00", 1,
                        "Liza Tan", "Corner sari-sari store"));
    }

    /** An inventory item with a quantity and a reorder level in pieces. */
    public static InventoryItem item(String id, String name, long onHand, long reorderLevel) {
        return InventoryItem.of(id, name, QuantityUnit.PIECES, Quantity.ofUnits(onHand),
                Quantity.ofUnits(reorderLevel), null);
    }

    /** Items where caps and seals are low. */
    public static List<InventoryItem> lowItems() {
        return List.of(item("caps", "Caps", 3, 20), item("seals", "Seals", 5, 20), item("labels", "Labels", 80, 20));
    }

    /** Items that are all fine. */
    public static List<InventoryItem> fineItems() {
        return List.of(item("caps", "Caps", 60, 20), item("seals", "Seals", 90, 20));
    }
}
