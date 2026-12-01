package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.Instant;

/** Tests for the Stage 7 fields and rules of {@link Customer} and {@link OwingSince}. */
public class CustomerModelTest {

    private static final Instant T0 = Instant.parse("2026-11-01T08:00:00Z");
    private static final Instant T1 = Instant.parse("2026-11-10T08:00:00Z");
    private static final Instant T2 = Instant.parse("2026-11-20T08:00:00Z");

    private static Customer.Builder base() {
        return Customer.builder().id("c1").name("Ana Reyes").createdAt(T0).creditEnabled(true)
                .creditLimitCentavos(50_000L);
    }

    @Test
    public void legacyFactoriesGiveEmptyStageSevenFields() {
        Customer c = Customer.of("c1", "Ana Reyes", null, true, 50_000L, 100L, 200L, 3, T0);
        assertEquals("", c.getAddress());
        assertEquals("", c.getLandmark());
        assertEquals(0, c.getGallonsHeld());
        assertEquals(0L, c.getDepositHeldCentavos());
        assertNull(c.getOwingSince());
        assertNull(c.getUtangClosedAt());
        assertNull(c.getUid());
        assertNull(c.getLinkedInto());
        assertFalse(c.isAppBuyer());
        assertFalse(c.isLinked());
        Customer fresh = Customer.create("Ana Reyes", null, false, 0L, T0);
        assertEquals(Customer.NEW_ID, fresh.getId());
        assertEquals(0L, fresh.getBalanceCentavos());
    }

    @Test
    public void builderHoldsEveryField() {
        Customer c = base().address("12 Mabini St").landmark("Blue gate").gallonsHeld(2)
                .depositHeldCentavos(30_000L).owingSince(T1).utangClosedAt(T2).uid("uid1").linkedInto("b1")
                .build();
        assertEquals("12 Mabini St", c.getAddress());
        assertEquals("Blue gate", c.getLandmark());
        assertEquals(2, c.getGallonsHeld());
        assertEquals(30_000L, c.getDepositHeldCentavos());
        assertEquals(T1, c.getOwingSince());
        assertEquals(T2, c.getUtangClosedAt());
        assertEquals("uid1", c.getUid());
        assertEquals("b1", c.getLinkedInto());
        assertTrue(c.isAppBuyer());
        assertTrue(c.isLinked());
    }

    @Test
    public void toBuilderRoundTrips() {
        Customer c = base().address("a").landmark("b").gallonsHeld(1).depositHeldCentavos(5L).owingSince(T1)
                .uid("u").build();
        assertEquals(c, c.toBuilder().build());
        assertEquals(c.hashCode(), c.toBuilder().build().hashCode());
        assertFalse(c.equals(c.toBuilder().gallonsHeld(2).build()));
        assertFalse(c.equals(c.toBuilder().linkedInto("x").build()));
    }

    @Test
    public void blankUidAndLinkAreNull() {
        Customer c = base().uid(" ").linkedInto("").build();
        assertNull(c.getUid());
        assertNull(c.getLinkedInto());
    }

    @Test
    public void textIsTrimmedAndLimited() {
        assertEquals("Blue gate", base().landmark("  Blue gate ").build().getLandmark());
        assertThrows(IllegalArgumentException.class,
                () -> base().address("x".repeat(Customer.MAX_TEXT_LENGTH + 1)).build());
    }

    @Test
    public void rejectsNegativeGallonsAndDeposit() {
        assertThrows(IllegalArgumentException.class, () -> base().gallonsHeld(-1).build());
        assertThrows(IllegalArgumentException.class, () -> base().depositHeldCentavos(-1L).build());
    }

    @Test
    public void owingSinceIsSetWhenTheBalanceGoesFromZeroToAboveZero() {
        Customer c = base().build().withBalanceChange(5_000L, T1);
        assertEquals(5_000L, c.getBalanceCentavos());
        assertEquals(T1, c.getOwingSince());
    }

    @Test
    public void owingSinceIsKeptWhileTheBalanceStaysAboveZero() {
        Customer c = base().build().withBalanceChange(5_000L, T1).withBalanceChange(2_000L, T2)
                .withBalanceChange(-3_000L, T2);
        assertEquals(4_000L, c.getBalanceCentavos());
        assertEquals(T1, c.getOwingSince());
    }

    @Test
    public void owingSinceIsClearedAtZero() {
        Customer c = base().build().withBalanceChange(5_000L, T1).withBalanceChange(-5_000L, T2);
        assertEquals(0L, c.getBalanceCentavos());
        assertNull(c.getOwingSince());
    }

    @Test
    public void owingSinceStartsAgainAfterBeingPaidOff() {
        Customer c = base().build().withBalanceChange(5_000L, T0).withBalanceChange(-5_000L, T1)
                .withBalanceChange(1_000L, T2);
        assertEquals(T2, c.getOwingSince());
    }

    @Test
    public void aRiseInTheBalanceReopensAClosedUtangButAFallDoesNot() {
        Customer closed = base().utangClosedAt(T1).build();
        assertNull(closed.withBalanceChange(100L, T2).getUtangClosedAt());
        Customer owing = base().balanceCentavos(500L).owingSince(T0).utangClosedAt(T1).build();
        assertEquals(T1, owing.withBalanceChange(-100L, T2).getUtangClosedAt());
    }

    @Test
    public void owingSinceRuleOnItsOwn() {
        assertEquals(T2, OwingSince.next(null, 0L, 100L, T2));
        assertEquals(T1, OwingSince.next(T1, 100L, 200L, T2));
        assertNull(OwingSince.next(T1, 100L, 0L, T2));
        assertNull(OwingSince.next(null, 0L, 0L, T2));
        assertEquals(T2, OwingSince.next(null, -50L, 100L, T2));
    }
}
