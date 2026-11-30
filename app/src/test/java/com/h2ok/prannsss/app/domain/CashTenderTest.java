package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class CashTenderTest {

    @Test
    public void changeIsCashMinusTotal() {
        CashTender tender = new CashTender(6_500L);
        assertTrue(tender.isEnough(10_000L));
        assertEquals(3_500L, tender.change(10_000L));
        assertEquals(0L, tender.shortfall(10_000L));
    }

    @Test
    public void exactCashGivesNoChange() {
        CashTender tender = new CashTender(6_500L);
        assertEquals(6_500L, tender.exactAmount());
        assertEquals(0L, tender.change(tender.exactAmount()));
    }

    @Test
    public void shortCashIsNotEnoughAndChangeThrows() {
        CashTender tender = new CashTender(6_500L);
        assertFalse(tender.isEnough(5_000L));
        assertEquals(1_500L, tender.shortfall(5_000L));
        try {
            tender.change(5_000L);
        } catch (ChangeCalculator.InsufficientCashException e) {
            assertEquals(1_500L, e.getShortfall());
            return;
        }
        throw new AssertionError("expected InsufficientCashException");
    }

    @Test
    public void quickAmountsAreExactThenBillsAboveTheTotal() {
        assertEquals(List.of(6_500L, 10_000L, 20_000L, 50_000L, 100_000L), new CashTender(6_500L).quickAmounts());
        assertEquals(List.of(25_000L, 50_000L, 100_000L), new CashTender(25_000L).quickAmounts());
    }

    @Test
    public void aBillEqualToTheTotalIsNotRepeated() {
        assertEquals(List.of(10_000L, 20_000L, 50_000L, 100_000L), new CashTender(10_000L).quickAmounts());
    }

    @Test
    public void totalAboveAllBillsOffersOnlyExact() {
        assertEquals(List.of(250_000L), new CashTender(250_000L).quickAmounts());
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeTotalIsRejected() {
        new CashTender(-1L);
    }
}
