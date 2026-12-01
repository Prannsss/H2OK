package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.report.CompletedAtBackfill;

import org.junit.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** The Stage 8 {@code completedAt} field of orders: written, read back and backfilled. */
public class OrderCompletedAtMapperTest {

    private static final Instant T0 = Instant.parse("2026-12-01T01:02:03Z");
    private static final Instant T1 = Instant.parse("2026-12-01T05:00:00Z");

    private static Order.Builder sale() {
        return new Order.Builder().id("o1").number(OrderNumber.assigned(42)).channel(Channel.WALK_IN)
                .fulfilment(Fulfilment.PICKUP).status(OrderStatus.COMPLETED)
                .paymentStatus(PaymentStatus.PAID).paymentMethod(PaymentMethod.CASH)
                .lines(List.of(OrderLine.of(LineKind.REFILL, "s1_t1", "Round 18.9 L", 2, 2500)))
                .subtotalCentavos(5000).totalCentavos(5000).createdAt(T0)
                .statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, T0)));
    }

    @Test
    public void completedAtIsWrittenAsATimestampAndReadBack() {
        Order order = sale().completedAt(T0).build();
        Map<String, Object> map = OrderMapper.toMap(order);

        assertEquals(new Timestamp(T0.getEpochSecond(), 0), map.get("completedAt"));
        Order back = OrderMapper.fromMap("o1", map);
        assertEquals(T0, back.getCompletedAt());
        assertEquals(order, back);
    }

    @Test
    public void anOrderWithoutCompletedAtDoesNotWriteTheField() {
        Order order = sale().build();
        Map<String, Object> map = OrderMapper.toMap(order);

        assertFalse(map.containsKey("completedAt"));
        assertNull(OrderMapper.fromMap("o1", map).getCompletedAt());
    }

    @Test
    public void aVoidedSaleKeepsItsCompletedAt() {
        Order voided = sale().completedAt(T0).build().voided(VoidReason.WRONG_ITEM, null, T1);
        Map<String, Object> map = OrderMapper.toMap(voided);

        assertEquals(new Timestamp(T0.getEpochSecond(), 0), map.get("completedAt"));
        assertEquals(T0, OrderMapper.fromMap("o1", map).getCompletedAt());
        assertFalse(OrderMapper.voidFields(voided).containsKey("completedAt"));
    }

    @Test
    public void completeFieldsFallBackToTheCompletedHistoryEntry() {
        Order legacy = sale().statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, T1))).build();

        Map<String, Object> fields = OrderMapper.completeFields(legacy);

        assertEquals(new Timestamp(T1.getEpochSecond(), 0), fields.get("completedAt"));
    }

    @Test
    public void backfillFieldsHoldOnlyCompletedAt() {
        Map<String, Object> fields = OrderMapper.completedAtFields(T1);

        assertEquals(1, fields.size());
        assertEquals(new Timestamp(T1.getEpochSecond(), 0), fields.get("completedAt"));
    }

    @Test
    public void aStoredDocumentWithoutCompletedAtNeedsTheBackfill() {
        Map<String, Object> stored = OrderMapper.toMap(sale().build());

        Order read = OrderMapper.fromMap("o1", stored);

        assertTrue(CompletedAtBackfill.needsBackfill(read));
    }
}
