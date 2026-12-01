package com.h2ok.prannsss.app.domain.customer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import com.h2ok.prannsss.app.domain.model.CreditAdjustReason;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Customer;

import org.junit.Test;

public class AdjustmentBuilderTest {

    private final AdjustmentBuilder builder = new AdjustmentBuilder(CustomerFixtures.CLOCK);

    private static Customer owing(long balance) {
        return CustomerFixtures.walkIn("c1", "Ana Reyes", balance);
    }

    private static CustomerChangeException.Problem problemOf(Runnable action) {
        return assertThrows(CustomerChangeException.class, action::run).getProblem();
    }

    @Test
    public void forgivingLowersTheBalance() {
        CustomerChange change = builder.build(owing(30_000L), CreditAdjustReason.FORGIVEN, -10_000L, null);
        assertEquals(20_000L, change.getAfter().getBalanceCentavos());
        CreditEntry entry = change.getCreditEntries().get(0);
        assertEquals(CreditEntryType.ADJUST, entry.getType());
        assertEquals(-10_000L, entry.getAmountCentavos());
        assertEquals(CreditAdjustReason.FORGIVEN, entry.getAdjustReason());
        assertEquals("Forgiven", entry.getNote());
    }

    @Test
    public void everyReasonButOtherWorksWithoutANote() {
        for (CreditAdjustReason reason : new CreditAdjustReason[] {CreditAdjustReason.CORRECTION,
                CreditAdjustReason.FORGIVEN, CreditAdjustReason.RETURNED_ITEM}) {
            CustomerChange change = builder.build(owing(30_000L), reason, -100L, "  ");
            assertEquals(reason, change.getCreditEntries().get(0).getAdjustReason());
        }
    }

    @Test
    public void otherNeedsANote() {
        assertEquals(CustomerChangeException.Problem.NOTE_REQUIRED, problemOf(
                () -> builder.build(owing(30_000L), CreditAdjustReason.OTHER, -100L, null)));
        assertEquals(CustomerChangeException.Problem.NOTE_REQUIRED, problemOf(
                () -> builder.build(owing(30_000L), CreditAdjustReason.OTHER, -100L, " \n ")));
    }

    @Test
    public void otherWithANoteKeepsItWithCleanSpacing() {
        CustomerChange change = builder.build(owing(30_000L), CreditAdjustReason.OTHER, 2_500L,
                "  Broken   seal \n found ");
        assertEquals("Broken seal found", change.getCreditEntries().get(0).getNote());
        assertEquals(32_500L, change.getAfter().getBalanceCentavos());
    }

    @Test
    public void raisingWhatIsOwedFromZeroSetsOwingSince() {
        CustomerChange change = builder.build(owing(0L), CreditAdjustReason.CORRECTION, 5_000L, "Missed sale");
        assertEquals(CustomerFixtures.NOW, change.getAfter().getOwingSince());
    }

    @Test
    public void loweringToZeroClearsOwingSince() {
        CustomerChange change = builder.build(owing(5_000L), CreditAdjustReason.FORGIVEN, -5_000L, null);
        assertEquals(0L, change.getAfter().getBalanceCentavos());
        assertNull(change.getAfter().getOwingSince());
    }

    @Test
    public void theBalanceCannotGoBelowZero() {
        assertEquals(CustomerChangeException.Problem.BELOW_ZERO, problemOf(
                () -> builder.build(owing(5_000L), CreditAdjustReason.CORRECTION, -5_001L, null)));
        assertEquals(CustomerChangeException.Problem.BELOW_ZERO, problemOf(
                () -> builder.build(owing(0L), CreditAdjustReason.CORRECTION, -1L, null)));
    }

    @Test
    public void exactlyToZeroIsAllowed() {
        CustomerChange change = builder.build(owing(5_000L), CreditAdjustReason.CORRECTION, -5_000L, null);
        assertEquals(0L, change.getAfter().getBalanceCentavos());
    }

    @Test
    public void aZeroAdjustmentIsRefused() {
        assertEquals(CustomerChangeException.Problem.AMOUNT_ZERO, problemOf(
                () -> builder.build(owing(5_000L), CreditAdjustReason.CORRECTION, 0L, null)));
    }

    @Test
    public void aTooLongNoteIsRefused() {
        assertEquals(CustomerChangeException.Problem.NOTE_TOO_LONG, problemOf(
                () -> builder.build(owing(5_000L), CreditAdjustReason.OTHER, -1L, "x".repeat(201))));
    }

    @Test
    public void raisingAboveTheLimitIsAllowedForTheOwner() {
        CustomerChange change = builder.build(owing(50_000L), CreditAdjustReason.CORRECTION, 1_000L, "Late entry");
        assertEquals(51_000L, change.getAfter().getBalanceCentavos());
    }
}
