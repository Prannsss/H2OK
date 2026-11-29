package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.ChangeCalculator.InsufficientCashException;
import org.junit.Test;

public class ChangeCalculatorTest {

    @Test
    public void specExampleWalkInChange() {
        // 2 x PHP 30 + PHP 5 cap = PHP 65, paid with PHP 100 -> change PHP 35
        assertEquals(3500L, ChangeCalculator.change(6500L, 10000L));
    }

    @Test
    public void exactCashGivesZeroChange() {
        assertEquals(0L, ChangeCalculator.change(12000L, 12000L));
        assertEquals(0L, ChangeCalculator.change(0L, 0L));
    }

    @Test
    public void changeWithCentavos() {
        assertEquals(5L, ChangeCalculator.change(9995L, 10000L));
    }

    @Test
    public void changeAtMaxValue() {
        assertEquals(0L, ChangeCalculator.change(Long.MAX_VALUE, Long.MAX_VALUE));
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeTotalRejected() {
        ChangeCalculator.change(-1L, 100L);
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeCashRejected() {
        ChangeCalculator.change(100L, -1L);
    }

    @Test
    public void insufficientCashThrowsWithShortfall() {
        try {
            ChangeCalculator.change(6500L, 6000L);
            throw new AssertionError("expected InsufficientCashException");
        } catch (InsufficientCashException e) {
            assertEquals(500L, e.getShortfall());
            assertTrue(e instanceof IllegalArgumentException);
        }
    }

    @Test
    public void insufficientCashShortfallLargerGap() {
        try {
            ChangeCalculator.change(12000L, 7000L);
            throw new AssertionError("expected InsufficientCashException");
        } catch (InsufficientCashException e) {
            assertEquals(5000L, e.getShortfall());
        }
    }

    @Test
    public void isEnoughWhenCashCoversTotal() {
        assertTrue(ChangeCalculator.isEnough(6500L, 10000L));
        assertTrue(ChangeCalculator.isEnough(6500L, 6500L));
        assertTrue(ChangeCalculator.isEnough(0L, 0L));
    }

    @Test
    public void isEnoughFalseWhenShort() {
        assertFalse(ChangeCalculator.isEnough(6500L, 6499L));
        assertFalse(ChangeCalculator.isEnough(1L, 0L));
    }

    @Test(expected = IllegalArgumentException.class)
    public void isEnoughRejectsNegativeTotal() {
        ChangeCalculator.isEnough(-1L, 0L);
    }

    @Test(expected = IllegalArgumentException.class)
    public void isEnoughRejectsNegativeCash() {
        ChangeCalculator.isEnough(0L, -1L);
    }
}
