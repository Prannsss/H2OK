package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Customer;

import org.junit.Test;

import java.time.Instant;

public class CreditCheckTest {

    private static final Instant T = Instant.parse("2026-11-30T08:00:00Z");

    private static Customer customer(boolean enabled, long limit, long balance) {
        return Customer.of("c1", "Ana", null, enabled, limit, balance, 0L, 0, T);
    }

    @Test
    public void withinLimitIsOkWithWouldBeBalance() {
        CreditCheck check = CreditCheck.evaluate(customer(true, 50_000L, 30_000L), 6_500L);
        assertEquals(CreditCheck.Outcome.OK, check.getOutcome());
        assertTrue(check.isAllowed());
        assertEquals(36_500L, check.getWouldBeBalanceCentavos());
        assertEquals(0L, check.getOverLimitByCentavos());
    }

    @Test
    public void exactlyAtTheLimitIsOk() {
        assertTrue(CreditCheck.evaluate(customer(true, 50_000L, 43_500L), 6_500L).isAllowed());
    }

    @Test
    public void overTheLimitIsRefusedWithAmount() {
        CreditCheck check = CreditCheck.evaluate(customer(true, 50_000L, 45_000L), 6_500L);
        assertEquals(CreditCheck.Outcome.OVER_LIMIT, check.getOutcome());
        assertFalse(check.isAllowed());
        assertEquals(51_500L, check.getWouldBeBalanceCentavos());
        assertEquals(1_500L, check.getOverLimitByCentavos());
    }

    @Test
    public void creditOffIsRefusedEvenWhenWithinLimit() {
        CreditCheck check = CreditCheck.evaluate(customer(false, 50_000L, 0L), 6_500L);
        assertEquals(CreditCheck.Outcome.CREDIT_OFF, check.getOutcome());
        assertEquals(6_500L, check.getWouldBeBalanceCentavos());
    }

    @Test
    public void creditOffWinsOverOverLimit() {
        assertEquals(CreditCheck.Outcome.CREDIT_OFF,
                CreditCheck.evaluate(customer(false, 1_000L, 0L), 6_500L).getOutcome());
    }

    @Test
    public void availableCreditFollowsLimitAndBalance() {
        assertEquals(20_000L, customer(true, 50_000L, 30_000L).availableCredit());
        assertEquals(0L, customer(true, 50_000L, 60_000L).availableCredit());
        assertEquals(0L, customer(false, 50_000L, 0L).availableCredit());
    }
}
