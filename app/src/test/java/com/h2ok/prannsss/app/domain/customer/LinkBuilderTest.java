package com.h2ok.prannsss.app.domain.customer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.ContainerEntryType;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Customer;

import org.junit.Test;

public class LinkBuilderTest {

    private final LinkBuilder builder = new LinkBuilder(CustomerFixtures.CLOCK);

    private static Customer walkIn() {
        return CustomerFixtures.withGallons(CustomerFixtures.walkIn("w1", "maria  dela cruz", 12_000L), 2,
                30_000L);
    }

    private static Customer buyer() {
        return CustomerFixtures.withGallons(CustomerFixtures.buyer("b1", "Maria Dela Cruz", 3_000L), 1, 15_000L);
    }

    @Test
    public void movesBalanceDepositAndGallonsToTheBuyer() {
        LinkChange link = builder.build(walkIn(), buyer());
        Customer walkInAfter = link.getWalkIn().getAfter();
        Customer buyerAfter = link.getBuyer().getAfter();
        assertEquals(0L, walkInAfter.getBalanceCentavos());
        assertEquals(0, walkInAfter.getGallonsHeld());
        assertEquals(0L, walkInAfter.getDepositHeldCentavos());
        assertNull(walkInAfter.getOwingSince());
        assertEquals(15_000L, buyerAfter.getBalanceCentavos());
        assertEquals(3, buyerAfter.getGallonsHeld());
        assertEquals(45_000L, buyerAfter.getDepositHeldCentavos());
    }

    @Test
    public void marksTheWalkInAsLinkedAndLeavesTheBuyerOpen() {
        LinkChange link = builder.build(walkIn(), buyer());
        assertEquals("b1", link.getWalkIn().getAfter().getLinkedInto());
        assertTrue(link.getWalkIn().getAfter().isLinked());
        assertNull(link.getBuyer().getAfter().getLinkedInto());
    }

    @Test
    public void writesMatchingAdjustEntriesOnBothSides() {
        LinkChange link = builder.build(walkIn(), buyer());
        CreditEntry out = link.getWalkIn().getCreditEntries().get(0);
        CreditEntry in = link.getBuyer().getCreditEntries().get(0);
        assertEquals(CreditEntryType.ADJUST, out.getType());
        assertEquals(CreditEntryType.ADJUST, in.getType());
        assertEquals(-12_000L, out.getAmountCentavos());
        assertEquals(12_000L, in.getAmountCentavos());
        assertEquals("w1", out.getCustomerId());
        assertEquals("b1", in.getCustomerId());
        assertEquals(LinkBuilder.MOVED_NOTE, out.getNote());
        assertEquals("Moved from walk-in record", in.getNote());
        assertEquals(link.getWalkIn().getBalanceDeltaCentavos(), out.getAmountCentavos());
        assertEquals(link.getBuyer().getBalanceDeltaCentavos(), in.getAmountCentavos());
    }

    @Test
    public void writesMatchingContainerEntriesOnBothSides() {
        LinkChange link = builder.build(walkIn(), buyer());
        ContainerEntry out = link.getWalkIn().getContainerEntries().get(0);
        ContainerEntry in = link.getBuyer().getContainerEntries().get(0);
        assertEquals(ContainerEntryType.RETURN, out.getType());
        assertEquals(ContainerEntryType.LEND, in.getType());
        assertEquals(2, out.getQty());
        assertEquals(2, in.getQty());
        assertEquals(30_000L, out.getDepositCentavos());
        assertEquals(30_000L, in.getDepositCentavos());
        assertEquals(-2, link.getWalkIn().getGallonsDelta());
        assertEquals(2, link.getBuyer().getGallonsDelta());
    }

    @Test
    public void movedBalanceSetsOwingSinceOnTheBuyerWhoOwedNothing() {
        Customer cleanBuyer = CustomerFixtures.buyer("b1", "Maria Dela Cruz", 0L);
        LinkChange link = builder.build(walkIn(), cleanBuyer);
        assertEquals(CustomerFixtures.NOW, link.getBuyer().getAfter().getOwingSince());
    }

    @Test
    public void movedBalanceKeepsTheBuyersOlderOwingSince() {
        LinkChange link = builder.build(walkIn(), buyer());
        assertEquals(CustomerFixtures.EARLIER, link.getBuyer().getAfter().getOwingSince());
    }

    @Test
    public void aWalkInWithNothingToMoveWritesNoEntries() {
        Customer empty = CustomerFixtures.walkIn("w1", "Maria Dela Cruz", 0L);
        LinkChange link = builder.build(empty, CustomerFixtures.buyer("b1", "Maria Dela Cruz", 0L));
        assertTrue(link.getWalkIn().getCreditEntries().isEmpty());
        assertTrue(link.getWalkIn().getContainerEntries().isEmpty());
        assertTrue(link.getBuyer().getCreditEntries().isEmpty());
        assertTrue(link.getBuyer().getContainerEntries().isEmpty());
        assertEquals("b1", link.getWalkIn().getAfter().getLinkedInto());
    }

    @Test
    public void reopensAClosedUtangOnTheBuyerWhenDebtMoves() {
        Customer closed = CustomerFixtures.buyer("b1", "Maria Dela Cruz", 0L).toBuilder()
                .utangClosedAt(CustomerFixtures.EARLIER).build();
        LinkChange link = builder.build(walkIn(), closed);
        assertNull(link.getBuyer().getAfter().getUtangClosedAt());
    }

    @Test
    public void refusesWhenTheyAreNotTheSamePerson() {
        Customer other = CustomerFixtures.buyer("b1", "Pedro Santos", 0L);
        CustomerChangeException e = assertThrows(CustomerChangeException.class,
                () -> builder.build(walkIn(), other));
        assertEquals(CustomerChangeException.Problem.NOT_A_MATCH, e.getProblem());
    }

    @Test
    public void refusesWhenAlreadyLinked() {
        Customer linked = walkIn().toBuilder().linkedInto("b9").build();
        CustomerChangeException e = assertThrows(CustomerChangeException.class,
                () -> builder.build(linked, buyer()));
        assertEquals(CustomerChangeException.Problem.ALREADY_LINKED, e.getProblem());
    }
}
