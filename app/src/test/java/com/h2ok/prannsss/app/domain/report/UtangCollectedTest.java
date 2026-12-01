package com.h2ok.prannsss.app.domain.report;

import static com.h2ok.prannsss.app.domain.report.ReportFixtures.payment;
import static org.junit.Assert.assertEquals;

import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class UtangCollectedTest {

    private static final ReportRange DEC_1 = ReportRange.day(LocalDate.of(2026, 12, 1));

    @Test
    public void addsPaymentsInTheRangeByMethod() {
        List<CreditEntry> entries = List.of(
                payment("p1", 100, PaymentMethod.CASH, "2026-12-01T09:00"),
                payment("p2", 50, PaymentMethod.CASH, "2026-12-01T17:00"),
                payment("p3", 30, PaymentMethod.GCASH, "2026-12-01T10:00"),
                payment("p4", 20, PaymentMethod.MAYA, "2026-12-01T11:00"));
        UtangCollected collected = UtangCollected.of(entries, DEC_1);
        assertEquals(20_000L, collected.getTotalCentavos());
        assertEquals(4, collected.getCount());
        assertEquals(15_000L, collected.getTotalCentavos(PaymentMethod.CASH));
        assertEquals(2, collected.getCount(PaymentMethod.CASH));
        assertEquals(3_000L, collected.getTotalCentavos(PaymentMethod.GCASH));
        assertEquals(2_000L, collected.getTotalCentavos(PaymentMethod.MAYA));
        assertEquals(0L, collected.getTotalCentavos(PaymentMethod.UTANG));
    }

    @Test
    public void ignoresPaymentsOutsideTheRangeAndTheEdgeIsExclusive() {
        List<CreditEntry> entries = List.of(
                payment("in1", 10, PaymentMethod.CASH, "2026-12-01T00:00"),
                payment("before", 99, PaymentMethod.CASH, "2026-11-30T23:59"),
                payment("after", 99, PaymentMethod.CASH, "2026-12-02T00:00"));
        UtangCollected collected = UtangCollected.of(entries, DEC_1);
        assertEquals(1_000L, collected.getTotalCentavos());
        assertEquals(1, collected.getCount());
    }

    @Test
    public void ignoresChargesAndAdjustments() {
        List<CreditEntry> entries = new ArrayList<>();
        entries.add(CreditEntry.charge("c1", 5_000L, null, ReportFixtures.manila("2026-12-01T09:00")));
        entries.add(payment("p1", 10, PaymentMethod.CASH, "2026-12-01T09:00"));
        UtangCollected collected = UtangCollected.of(entries, DEC_1);
        assertEquals(1_000L, collected.getTotalCentavos());
        assertEquals(1, collected.getCount());
    }

    @Test
    public void aDepositRefundTakenOffTheUtangIsNotMoneyReceived() {
        List<CreditEntry> entries = List.of(payment("refund", 150, null, "2026-12-01T09:00"));
        UtangCollected collected = UtangCollected.of(entries, DEC_1);
        assertEquals(0L, collected.getTotalCentavos());
        assertEquals(0, collected.getCount());
    }

    @Test
    public void emptyGivesZero() {
        UtangCollected collected = UtangCollected.of(List.of(), DEC_1);
        assertEquals(0L, collected.getTotalCentavos());
        assertEquals(collected, UtangCollected.of(List.of(), DEC_1));
    }
}
