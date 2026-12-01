package com.h2ok.prannsss.app.domain.customer;

import static org.junit.Assert.assertEquals;

import com.h2ok.prannsss.app.domain.model.Customer;

import org.junit.Test;

public class CreditStatusTest {

    /** A customer with a PHP 500 limit (50,000 centavos). */
    private static Customer owing(long balance) {
        return CustomerFixtures.walkIn("c1", "Ana Reyes", balance);
    }

    @Test
    public void nothingOwedIsOk() {
        assertEquals(CreditStatus.OK, CreditStatus.of(owing(0L)));
    }

    @Test
    public void justBelowEightyPercentIsOk() {
        assertEquals(CreditStatus.OK, CreditStatus.of(owing(39_500L)));
    }

    @Test
    public void eightyPercentIsNear() {
        assertEquals(CreditStatus.NEAR, CreditStatus.of(owing(40_000L)));
    }

    @Test
    public void justBelowTheLimitIsNear() {
        assertEquals(CreditStatus.NEAR, CreditStatus.of(owing(49_999L)));
    }

    @Test
    public void theLimitIsLimit() {
        assertEquals(CreditStatus.LIMIT, CreditStatus.of(owing(50_000L)));
    }

    @Test
    public void aboveTheLimitIsLimit() {
        assertEquals(CreditStatus.LIMIT, CreditStatus.of(owing(60_000L)));
    }

    @Test
    public void creditOffIsOffEvenWhenOwing() {
        Customer off = owing(10_000L).toBuilder().creditEnabled(false).build();
        assertEquals(CreditStatus.OFF, CreditStatus.of(off));
    }

    @Test
    public void closedAtZeroIsClosed() {
        Customer closed = owing(0L).toBuilder().utangClosedAt(CustomerFixtures.NOW).build();
        assertEquals(CreditStatus.CLOSED, CreditStatus.of(closed));
    }

    @Test
    public void closedWinsOverCreditOff() {
        Customer closed = owing(0L).toBuilder().creditEnabled(false).utangClosedAt(CustomerFixtures.NOW).build();
        assertEquals(CreditStatus.CLOSED, CreditStatus.of(closed));
    }

    @Test
    public void closedTimeWithABalanceIsNotClosed() {
        Customer stale = owing(40_000L).toBuilder().utangClosedAt(CustomerFixtures.EARLIER).build();
        assertEquals(CreditStatus.NEAR, CreditStatus.of(stale));
    }

    @Test
    public void balanceOnAZeroLimitIsLimit() {
        Customer zero = owing(100L).toBuilder().creditLimitCentavos(0L).build();
        assertEquals(CreditStatus.LIMIT, CreditStatus.of(zero));
        assertEquals(CreditStatus.OK, CreditStatus.of(owing(0L).toBuilder().creditLimitCentavos(0L).build()));
    }

    @Test
    public void percentUsedRoundsDown() {
        assertEquals(0, CreditStatus.percentUsed(owing(0L)));
        assertEquals(79, CreditStatus.percentUsed(owing(39_999L)));
        assertEquals(80, CreditStatus.percentUsed(owing(40_000L)));
        assertEquals(100, CreditStatus.percentUsed(owing(50_000L)));
        assertEquals(120, CreditStatus.percentUsed(owing(60_000L)));
        assertEquals(100, CreditStatus.percentUsed(owing(1L).toBuilder().creditLimitCentavos(0L).build()));
    }
}
