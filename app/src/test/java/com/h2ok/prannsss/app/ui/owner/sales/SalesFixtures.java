package com.h2ok.prannsss.app.ui.owner.sales;

import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.VoidReason;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Orders and settings for the sales tests and previews. */
public final class SalesFixtures {

    /** 4:05 PM in Manila on 2026-11-30. */
    public static final Instant SALE_TIME = Instant.parse("2026-11-30T08:05:00Z");

    private static final long REFILL_PRICE = 3_000L;
    private static final long CAP_PRICE = 500L;
    private static final long WALK_IN_TOTAL = 6_500L;

    private SalesFixtures() {
    }

    /** The two lines of the spec walk-in: 2 round refills and a cap, 65 pesos. */
    public static List<OrderLine> walkInLines() {
        return List.of(
                OrderLine.of(LineKind.REFILL, "round5_purified", "Round 5-gal · Purified", 2,
                        REFILL_PRICE),
                OrderLine.of(LineKind.ADDON, "cap", "Cap", 1, CAP_PRICE));
    }

    private static Order.Builder base(String id, OrderNumber number, Instant at) {
        return new Order.Builder()
                .id(id)
                .number(number)
                .channel(Channel.WALK_IN)
                .fulfilment(Fulfilment.PICKUP)
                .status(OrderStatus.COMPLETED)
                .lines(walkInLines())
                .subtotalCentavos(WALK_IN_TOTAL)
                .totalCentavos(WALK_IN_TOTAL)
                .createdAt(at)
                .stockUsed(Map.of("caps", Quantity.ofUnits(1)));
    }

    /** The spec walk-in: cash 100 pesos, change 35 pesos. */
    public static Order cashSale(String id, int sequence, Instant at) {
        return base(id, OrderNumber.assigned(sequence), at)
                .paymentStatus(PaymentStatus.PAID)
                .paymentMethod(PaymentMethod.CASH)
                .cash(10_000L, 3_500L)
                .build();
    }

    /** The same sale paid by demo GCash. */
    public static Order gcashSale(String id, int sequence, Instant at) {
        return base(id, OrderNumber.assigned(sequence), at)
                .paymentStatus(PaymentStatus.PAID)
                .paymentMethod(PaymentMethod.GCASH)
                .paymentRef("GC-DEMO-4F7K2Q")
                .build();
    }

    /** The same sale paid by demo Maya. */
    public static Order mayaSale(String id, int sequence, Instant at) {
        return base(id, OrderNumber.assigned(sequence), at)
                .paymentStatus(PaymentStatus.PAID)
                .paymentMethod(PaymentMethod.MAYA)
                .paymentRef("MY-DEMO-8H3N5X")
                .build();
    }

    /** The same sale on utang for a customer. */
    public static Order utangSale(String id, int sequence, Instant at, String customerId,
            String customerName) {
        return base(id, OrderNumber.assigned(sequence), at)
                .paymentStatus(PaymentStatus.ON_CREDIT)
                .paymentMethod(PaymentMethod.UTANG)
                .customer(customerId, customerName)
                .build();
    }

    /** A cash sale made offline, still holding its OFF- number. */
    public static Order pendingSale(String id, Instant at) {
        return base(id, OrderNumber.pending("K7M2QX"), at)
                .paymentStatus(PaymentStatus.PAID)
                .paymentMethod(PaymentMethod.CASH)
                .cash(10_000L, 3_500L)
                .build();
    }

    /** Voids an order with a reason and no note. */
    public static Order voided(Order order, VoidReason reason, String note) {
        return order.voided(reason, note, order.getCreatedAt().plusSeconds(1_800L));
    }

    /** Station settings with the name and phone used on receipts. */
    public static StationSettings station() {
        return StationSettings.defaults();
    }
}
