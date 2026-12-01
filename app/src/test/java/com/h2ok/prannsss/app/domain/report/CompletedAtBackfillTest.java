package com.h2ok.prannsss.app.domain.report;

import static com.h2ok.prannsss.app.domain.report.ReportFixtures.manila;
import static com.h2ok.prannsss.app.domain.report.ReportFixtures.refill;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.StatusChange;

import org.junit.Test;

import java.time.Instant;
import java.util.List;

public class CompletedAtBackfillTest {

    private static Order appCompleted(Instant historyAt) {
        Order order = ReportFixtures.order("a1", Channel.APP, Fulfilment.DELIVERY, OrderStatus.COMPLETED,
                PaymentStatus.PAID, PaymentMethod.CASH, manila("2026-12-01T08:00"), null, 2_000L, 0L, 0L, refill(1));
        return historyAt == null ? order
                : order.toBuilder().statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, historyAt)))
                .build();
    }

    @Test
    public void usesTheCompletedEntryOfTheStatusHistory() {
        Instant at = manila("2026-12-01T11:00");
        assertEquals(at, CompletedAtBackfill.backfillFor(appCompleted(at)));
    }

    @Test
    public void aWalkInWithoutHistoryFallsBackToItsCreationTime() {
        Order walkIn = ReportFixtures.walkIn("w1", "2026-12-01T10:00", refill(1)).toBuilder().completedAt(null)
                .statusHistory(List.of()).build();
        assertEquals(manila("2026-12-01T10:00"), CompletedAtBackfill.backfillFor(walkIn));
    }

    @Test
    public void anAppOrderWithoutAHistoryEntryHasNoTime() {
        assertNull(CompletedAtBackfill.backfillFor(appCompleted(null)));
    }

    @Test
    public void ordersThatNeverCompletedHaveNoTime() {
        Order pending = ReportFixtures.order("p1", Channel.APP, Fulfilment.PICKUP, OrderStatus.PENDING,
                PaymentStatus.UNPAID, PaymentMethod.CASH, manila("2026-12-01T08:00"), null, 0L, 0L, 0L, refill(1));
        assertNull(CompletedAtBackfill.backfillFor(pending));
        assertFalse(CompletedAtBackfill.needsBackfill(pending));
    }

    @Test
    public void aVoidedOrderStillGetsItsCompletionTime() {
        Order sold = ReportFixtures.walkIn("w2", "2026-12-01T10:00", refill(1)).toBuilder().completedAt(null).build();
        Order voided = ReportFixtures.voided(sold, "2026-12-01T12:00");
        assertEquals(manila("2026-12-01T10:00"), CompletedAtBackfill.backfillFor(voided));
    }

    @Test
    public void effectiveTimePrefersTheStoredValue() {
        Order order = appCompleted(manila("2026-12-01T11:00")).toBuilder().completedAt(manila("2026-12-01T12:30"))
                .build();
        assertEquals(manila("2026-12-01T12:30"), CompletedAtBackfill.effectiveCompletedAt(order));
        assertFalse(CompletedAtBackfill.needsBackfill(order));
        assertSame(order, CompletedAtBackfill.apply(order));
    }

    @Test
    public void applyFillsInTheMissingValue() {
        Order older = appCompleted(manila("2026-12-01T11:00"));
        assertTrue(CompletedAtBackfill.needsBackfill(older));
        Order fixed = CompletedAtBackfill.apply(older);
        assertEquals(manila("2026-12-01T11:00"), fixed.getCompletedAt());
        assertEquals(older.getTotalCentavos(), fixed.getTotalCentavos());
    }
}
