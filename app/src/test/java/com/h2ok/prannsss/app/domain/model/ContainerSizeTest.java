package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ContainerSizeTest {

    private static ContainerSize round5(boolean active) {
        return ContainerSize.of("round5", "Round 5-gal", "R5", Quantity.parse("18.9"), "round5", 1, active);
    }

    @Test
    public void createsWithTrimmedTextAndKeepsFields() {
        ContainerSize size = ContainerSize.of(" round5 ", "  Round 5-gal ", " R5 ", Quantity.parse("18.9"),
                " round5 ", 2, true);
        assertEquals("round5", size.getId());
        assertEquals("Round 5-gal", size.getName());
        assertEquals("R5", size.getShortName());
        assertEquals(Quantity.parse("18.9"), size.getLiters());
        assertEquals("round5", size.getIcon());
        assertEquals(2, size.getSortOrder());
        assertTrue(size.isActive());
    }

    @Test
    public void emptyIconIsAllowed() {
        assertEquals("", ContainerSize.of("x", "Jug", "J", Quantity.ofUnits(4), "", 0, true).getIcon());
    }

    @Test
    public void rejectsBlankNames() {
        assertThrows(IllegalArgumentException.class,
                () -> ContainerSize.of("x", "   ", "R5", Quantity.ofUnits(1), "", 0, true));
        assertThrows(IllegalArgumentException.class,
                () -> ContainerSize.of("x", "Round", "  ", Quantity.ofUnits(1), "", 0, true));
    }

    @Test
    public void rejectsNamesLongerThanFortyCharacters() {
        String forty = "a".repeat(40);
        assertEquals(forty, ContainerSize.of("x", forty, "R", Quantity.ofUnits(1), "", 0, true).getName());
        assertThrows(IllegalArgumentException.class,
                () -> ContainerSize.of("x", forty + "a", "R", Quantity.ofUnits(1), "", 0, true));
    }

    @Test
    public void rejectsZeroOrNegativeLiters() {
        assertThrows(IllegalArgumentException.class,
                () -> ContainerSize.of("x", "Round", "R", Quantity.ZERO, "", 0, true));
        assertThrows(IllegalArgumentException.class,
                () -> ContainerSize.of("x", "Round", "R", Quantity.ofUnits(-1), "", 0, true));
    }

    @Test
    public void rejectsBlankId() {
        assertThrows(IllegalArgumentException.class,
                () -> ContainerSize.of(" ", "Round", "R", Quantity.ofUnits(1), "", 0, true));
    }

    @Test
    public void withersChangeOneFieldOnly() {
        ContainerSize size = round5(true);
        ContainerSize hidden = size.withActive(false);
        assertFalse(hidden.isActive());
        assertEquals(size.getName(), hidden.getName());
        assertTrue(size.isActive());

        ContainerSize moved = size.withSortOrder(7);
        assertEquals(7, moved.getSortOrder());
        assertEquals(1, size.getSortOrder());
    }

    @Test
    public void equalsAndHashCodeCoverAllFields() {
        assertEquals(round5(true), round5(true));
        assertEquals(round5(true).hashCode(), round5(true).hashCode());
        assertFalse(round5(true).equals(round5(false)));
        assertFalse(round5(true).equals(round5(true).withSortOrder(9)));
    }

    @Test
    public void toStringNamesTheSize() {
        assertTrue(round5(true).toString().contains("Round 5-gal"));
    }
}
