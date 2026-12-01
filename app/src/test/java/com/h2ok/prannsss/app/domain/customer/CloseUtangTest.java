package com.h2ok.prannsss.app.domain.customer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Customer;

import org.junit.Test;

public class CloseUtangTest {

    private final CloseUtang closer = new CloseUtang(CustomerFixtures.CLOCK);

    @Test
    public void closesAtZeroAndKeepsEverythingElse() {
        Customer paid = CustomerFixtures.walkIn("c1", "Ana Reyes", 0L);
        CustomerChange change = closer.build(paid);
        assertEquals(CustomerFixtures.NOW, change.getAfter().getUtangClosedAt());
        assertEquals(paid.getName(), change.getAfter().getName());
        assertEquals(0L, change.getAfter().getBalanceCentavos());
        assertTrue(change.getCreditEntries().isEmpty());
        assertTrue(change.getContainerEntries().isEmpty());
    }

    @Test
    public void refusesWhileSomethingIsOwed() {
        CustomerChangeException e = assertThrows(CustomerChangeException.class,
                () -> closer.build(CustomerFixtures.walkIn("c1", "Ana Reyes", 1L)));
        assertEquals(CustomerChangeException.Problem.BALANCE_NOT_ZERO, e.getProblem());
    }

    @Test
    public void refusesWhenAlreadyClosed() {
        Customer closed = CustomerFixtures.walkIn("c1", "Ana Reyes", 0L).toBuilder()
                .utangClosedAt(CustomerFixtures.EARLIER).build();
        CustomerChangeException e = assertThrows(CustomerChangeException.class, () -> closer.build(closed));
        assertEquals(CustomerChangeException.Problem.ALREADY_CLOSED, e.getProblem());
    }

    @Test
    public void aNewChargeReopensTheUtang() {
        Customer closed = closer.build(CustomerFixtures.walkIn("c1", "Ana Reyes", 0L)).getAfter();
        Customer reopened = closed.withBalanceChange(5_000L, CustomerFixtures.NOW.plusSeconds(60));
        assertNull(reopened.getUtangClosedAt());
        assertEquals(CustomerFixtures.NOW.plusSeconds(60), reopened.getOwingSince());
    }

    @Test
    public void aChangeThatAddsNothingKeepsTheClosedTime() {
        Customer closed = CustomerFixtures.walkIn("c1", "Ana Reyes", 0L).toBuilder()
                .utangClosedAt(CustomerFixtures.EARLIER).build();
        assertEquals(CustomerFixtures.EARLIER, closed.withBalanceChange(0L, CustomerFixtures.NOW)
                .getUtangClosedAt());
    }
}
