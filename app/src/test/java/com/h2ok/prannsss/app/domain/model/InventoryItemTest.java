package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import org.junit.Test;

public class InventoryItemTest {

    private static InventoryItem caps(String onHand, String reorder) {
        return InventoryItem.of("caps", "Caps", QuantityUnit.PIECES, Quantity.parse(onHand),
                Quantity.parse(reorder), null);
    }

    @Test
    public void keepsFieldsAndAllowsNegativeOnHand() {
        InventoryItem item = caps("-3", "10");
        assertEquals("Caps", item.getName());
        assertEquals(QuantityUnit.PIECES, item.getUnit());
        assertEquals(Quantity.ofUnits(-3), item.getOnHand());
        assertEquals(Quantity.ofUnits(10), item.getReorderLevel());
        assertNull(item.getLastStockInAt());
    }

    @Test
    public void isLowWhenBelowPositiveReorderLevel() {
        assertTrue(caps("9.999", "10").isLow());
        assertTrue(caps("-1", "10").isLow());
    }

    @Test
    public void isNotLowAtOrAboveReorderLevel() {
        assertFalse(caps("10", "10").isLow());
        assertFalse(caps("97", "10").isLow());
    }

    @Test
    public void zeroReorderLevelIsNeverLow() {
        assertFalse(caps("0", "0").isLow());
        assertFalse(caps("-5", "0").isLow());
    }

    @Test
    public void rejectsNegativeReorderLevelAndBlankName() {
        assertThrows(IllegalArgumentException.class, () -> caps("1", "-1"));
        assertThrows(IllegalArgumentException.class, () -> InventoryItem.of("caps", " ",
                QuantityUnit.PIECES, Quantity.ZERO, Quantity.ZERO, null));
    }

    @Test
    public void withersReturnNewItems() {
        InventoryItem item = caps("5", "10");
        assertEquals(Quantity.ofUnits(100), item.withOnHand(Quantity.ofUnits(100)).getOnHand());
        assertFalse(item.withReorderLevel(Quantity.ZERO).isLow());
        assertThrows(IllegalArgumentException.class, () -> item.withReorderLevel(Quantity.ofUnits(-1)));
        Instant when = Instant.parse("2026-11-29T00:00:00Z");
        assertEquals(when, item.withLastStockInAt(when).getLastStockInAt());
        assertEquals(Quantity.ofUnits(5), item.getOnHand());
    }

    @Test
    public void equalsAndHashCode() {
        assertEquals(caps("5", "10"), caps("5", "10"));
        assertEquals(caps("5", "10").hashCode(), caps("5", "10").hashCode());
        assertFalse(caps("5", "10").equals(caps("6", "10")));
    }
}
