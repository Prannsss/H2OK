package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import org.junit.Test;

public class StockMovementTest {

    private static final Instant NOW = Instant.parse("2026-11-29T08:00:00Z");

    @Test
    public void stockInKeepsFieldsAndHasNoIdUntilSaved() {
        StockMovement in = StockMovement.stockIn("caps", Quantity.ofUnits(100), 5_000L, NOW, " delivery ");
        assertEquals(StockMovementType.IN, in.getType());
        assertEquals("caps", in.getItemId());
        assertEquals(Quantity.ofUnits(100), in.getQty());
        assertEquals(Long.valueOf(5_000L), in.getCostCentavos());
        assertNull(in.getReason());
        assertEquals("delivery", in.getNote());
        assertEquals(NOW, in.getAt());
        assertNull(in.getId());
        assertEquals("saved-1", in.withId("saved-1").getId());
    }

    @Test
    public void stockInNeedsPositiveQuantity() {
        assertThrows(IllegalArgumentException.class,
                () -> StockMovement.stockIn("caps", Quantity.ZERO, null, NOW, ""));
        assertThrows(IllegalArgumentException.class,
                () -> StockMovement.stockIn("caps", Quantity.ofUnits(-1), null, NOW, ""));
    }

    @Test
    public void stockInCostCanBeUnknownButNotNegative() {
        assertNull(StockMovement.stockIn("caps", Quantity.ofUnits(1), null, NOW, "").getCostCentavos());
        assertThrows(IllegalArgumentException.class,
                () -> StockMovement.stockIn("caps", Quantity.ofUnits(1), -1L, NOW, ""));
    }

    @Test
    public void adjustNeedsAReason() {
        assertThrows(NullPointerException.class,
                () -> StockMovement.adjust("caps", Quantity.ofUnits(-3), null, "", NOW));
    }

    @Test
    public void adjustKeepsSignedQuantityAndReason() {
        StockMovement damaged = StockMovement.adjust("caps", Quantity.ofUnits(-3), AdjustReason.DAMAGED,
                "cracked", NOW);
        assertEquals(StockMovementType.ADJUST, damaged.getType());
        assertEquals(Quantity.ofUnits(-3), damaged.getQty());
        assertEquals(AdjustReason.DAMAGED, damaged.getReason());
        assertNull(damaged.getCostCentavos());
    }

    @Test
    public void adjustRejectsZeroQuantity() {
        assertThrows(IllegalArgumentException.class,
                () -> StockMovement.adjust("caps", Quantity.ZERO, AdjustReason.OTHER, "", NOW));
    }

    @Test
    public void noteIsOptionalButLimitedToTwoHundredCharacters() {
        assertEquals("", StockMovement.adjust("caps", Quantity.ofUnits(1), AdjustReason.OTHER, "", NOW)
                .getNote());
        assertThrows(IllegalArgumentException.class, () -> StockMovement.adjust("caps", Quantity.ofUnits(1),
                AdjustReason.OTHER, "n".repeat(201), NOW));
        assertThrows(IllegalArgumentException.class, () -> StockMovement.stockIn("caps", Quantity.ofUnits(1),
                null, NOW, "n".repeat(201)));
    }

    @Test
    public void blankItemIdIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> StockMovement.stockIn(" ", Quantity.ofUnits(1), null, NOW, ""));
    }

    @Test
    public void withIdRejectsBlankId() {
        StockMovement in = StockMovement.stockIn("caps", Quantity.ofUnits(1), null, NOW, "");
        assertThrows(IllegalArgumentException.class, () -> in.withId(""));
    }

    @Test
    public void equalsIncludesEveryField() {
        StockMovement a = StockMovement.adjust("caps", Quantity.ofUnits(-3), AdjustReason.LOST, "x", NOW);
        StockMovement b = StockMovement.adjust("caps", Quantity.ofUnits(-3), AdjustReason.LOST, "x", NOW);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertFalse(a.equals(StockMovement.adjust("caps", Quantity.ofUnits(-3), AdjustReason.OTHER, "x", NOW)));
        assertTrue(a.toString().contains("ADJUST"));
    }

    @Test
    public void sale_storesNegativeQuantity() {
        StockMovement m = StockMovement.sale("caps", Quantity.ofUnits(2), "WR-0001",
                Instant.parse("2026-11-29T00:00:00Z"));
        assertEquals(Quantity.ofUnits(-2), m.getQty());
        assertEquals(StockMovementType.SALE, m.getType());
    }

    @Test(expected = IllegalArgumentException.class)
    public void sale_rejectsZero() {
        StockMovement.sale("caps", Quantity.ZERO, "", Instant.EPOCH);
    }

    @Test
    public void voidReversal_storesPositiveQuantity() {
        StockMovement m = StockMovement.voidReversal("caps", Quantity.ofUnits(2), "",
                Instant.EPOCH);
        assertEquals(Quantity.ofUnits(2), m.getQty());
    }

    @Test
    public void restore_keepsIdAndTime() {
        Instant at = Instant.parse("2026-11-29T01:02:03Z");
        StockMovement m = StockMovement.restore("m1", "caps", StockMovementType.ADJUST,
                Quantity.ofUnits(-3), null, AdjustReason.DAMAGED, "", at);
        assertEquals("m1", m.getId());
        assertEquals(at, m.getAt());
    }

    @Test(expected = IllegalArgumentException.class)
    public void restore_stillChecksRules() {
        StockMovement.restore("m1", "caps", StockMovementType.ADJUST, Quantity.ofUnits(-3), null,
                null, "", Instant.EPOCH);
    }
}
