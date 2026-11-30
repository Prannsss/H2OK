package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.StockMovement;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

public class SaleWriteMathTest {

    private static final Instant AT = Instant.parse("2026-11-30T03:00:00Z");

    @Test
    public void stockDeltasSumPerItemInFirstSeenOrder() {
        List<StockMovement> movements = List.of(
                StockMovement.sale("water", Quantity.ofMilli(18_900), "s", AT),
                StockMovement.sale("caps", Quantity.ofMilli(1_000), "s", AT),
                StockMovement.sale("water", Quantity.ofMilli(18_900), "s", AT));
        Map<String, Long> deltas = SaleWriteMath.stockDeltas(movements);
        assertEquals(List.of("water", "caps"), List.copyOf(deltas.keySet()));
        assertEquals(-37_800L, (long) deltas.get("water"));
        assertEquals(-1_000L, (long) deltas.get("caps"));
    }

    @Test
    public void voidReversalDeltasArePositive() {
        Map<String, Long> deltas = SaleWriteMath.stockDeltas(
                List.of(StockMovement.voidReversal("water", Quantity.ofMilli(18_900), "v", AT)));
        assertEquals(18_900L, (long) deltas.get("water"));
    }

    @Test
    public void noMovementsMeansNoDeltas() {
        assertEquals(0, SaleWriteMath.stockDeltas(List.of()).size());
    }

    @Test
    public void missingCounterHandsOutOneAndStoresTwo() {
        SaleWriteMath.NumberTake take = SaleWriteMath.takeNumber(null);
        assertEquals(1, take.getNumber());
        assertEquals(2L, take.getNextToStore());
    }

    @Test
    public void storedCounterIsTakenAndAdvancedByExactlyOne() {
        SaleWriteMath.NumberTake take = SaleWriteMath.takeNumber(42L);
        assertEquals(42, take.getNumber());
        assertEquals(43L, take.getNextToStore());
    }

    @Test
    public void consecutiveTakesNeverSkipOrRepeat() {
        Long stored = null;
        for (int expected = 1; expected <= 50; expected++) {
            SaleWriteMath.NumberTake take = SaleWriteMath.takeNumber(stored);
            assertEquals(expected, take.getNumber());
            stored = take.getNextToStore();
        }
    }

    @Test
    public void badCounterValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> SaleWriteMath.takeNumber(0L));
        assertThrows(IllegalArgumentException.class, () -> SaleWriteMath.takeNumber(-3L));
        assertThrows(IllegalArgumentException.class,
                () -> SaleWriteMath.takeNumber((long) Integer.MAX_VALUE));
    }

    @Test
    public void todayIsMidnightToMidnightInTheStationZone() {
        ZoneId manila = ZoneId.of("Asia/Manila");
        // 2026-11-30 23:30 in Manila is 15:30 UTC the same day.
        Clock lateEvening = Clock.fixed(Instant.parse("2026-11-30T15:30:00Z"), ZoneOffset.UTC);
        SaleWriteMath.DayRange range = SaleWriteMath.today(manila, lateEvening);
        assertEquals(Instant.parse("2026-11-29T16:00:00Z"), range.getStart());
        assertEquals(Instant.parse("2026-11-30T16:00:00Z"), range.getEnd());
    }

    @Test
    public void justAfterMidnightBelongsToTheNewDay() {
        ZoneId manila = ZoneId.of("Asia/Manila");
        // 2026-12-01 00:05 in Manila is 2026-11-30 16:05 UTC.
        Clock clock = Clock.fixed(Instant.parse("2026-11-30T16:05:00Z"), ZoneOffset.UTC);
        SaleWriteMath.DayRange range = SaleWriteMath.today(manila, clock);
        assertEquals(Instant.parse("2026-11-30T16:00:00Z"), range.getStart());
        assertEquals(Instant.parse("2026-12-01T16:00:00Z"), range.getEnd());
    }
}
