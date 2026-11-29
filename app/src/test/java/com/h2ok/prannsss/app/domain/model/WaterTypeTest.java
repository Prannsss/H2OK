package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WaterTypeTest {

    @Test
    public void createsWithTrimmedName() {
        WaterType type = WaterType.of("purified", "  Purified ", 1, true);
        assertEquals("purified", type.getId());
        assertEquals("Purified", type.getName());
        assertEquals(1, type.getSortOrder());
        assertTrue(type.isActive());
    }

    @Test
    public void rejectsBlankNameOrId() {
        assertThrows(IllegalArgumentException.class, () -> WaterType.of("p", "  ", 1, true));
        assertThrows(IllegalArgumentException.class, () -> WaterType.of("", "Purified", 1, true));
    }

    @Test
    public void rejectsNameLongerThanFortyCharacters() {
        assertThrows(IllegalArgumentException.class,
                () -> WaterType.of("p", "b".repeat(41), 1, true));
    }

    @Test
    public void withersChangeOneFieldOnly() {
        WaterType type = WaterType.of("purified", "Purified", 1, true);
        WaterType off = type.withActive(false);
        assertFalse(off.isActive());
        assertEquals("Purified", off.getName());
        assertEquals(4, type.withSortOrder(4).getSortOrder());
        assertEquals(1, type.getSortOrder());
    }

    @Test
    public void equalsAndHashCode() {
        WaterType a = WaterType.of("purified", "Purified", 1, true);
        WaterType b = WaterType.of("purified", "Purified", 1, true);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertFalse(a.equals(a.withActive(false)));
    }
}
