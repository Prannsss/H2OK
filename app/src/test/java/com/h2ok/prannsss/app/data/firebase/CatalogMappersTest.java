package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.google.firebase.Timestamp;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.AdjustReason;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.domain.model.Recipe;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;
import com.h2ok.prannsss.app.domain.model.WaterType;

import org.junit.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public class CatalogMappersTest {

    private static final Instant AT = Instant.parse("2026-11-29T08:30:15.123Z");

    private static Recipe recipe() {
        return Recipe.empty().with("caps", Quantity.ofUnits(1))
                .with("water_purified", Quantity.ofMilli(18_900));
    }

    private static void assertRejected(Runnable action) {
        try {
            action.run();
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    @Test
    public void containerSizeRoundTripAndWireFormat() {
        ContainerSize s = ContainerSize.of("round5", "Round 5-gallon", "Round 5-gal",
                Quantity.ofMilli(18_900), "round5", 2, false);
        Map<String, Object> map = ContainerSizeMapper.toMap(s);
        assertEquals(18_900L, map.get("litersMilli"));
        assertEquals(false, map.get("active"));
        assertEquals(s, ContainerSizeMapper.fromMap("round5", map));
    }

    @Test
    public void containerSizeMissingOptionalsDefault() {
        Map<String, Object> map = new HashMap<>();
        map.put("name", "4 L jug");
        map.put("litersMilli", 4000L);
        ContainerSize s = ContainerSizeMapper.fromMap("jug4", map);
        assertEquals("4 L jug", s.getShortName());
        assertEquals("", s.getIcon());
        assertEquals(0, s.getSortOrder());
        assertTrue(s.isActive());
    }

    @Test
    public void containerSizeMissingLitersIsRejected() {
        Map<String, Object> map = new HashMap<>();
        map.put("name", "4 L jug");
        assertRejected(() -> ContainerSizeMapper.fromMap("jug4", map));
    }

    @Test
    public void waterTypeRoundTripAndDefaults() {
        WaterType t = WaterType.of("mineral", "Mineral", 1, false);
        assertEquals(t, WaterTypeMapper.fromMap("mineral", WaterTypeMapper.toMap(t)));
        Map<String, Object> bare = new HashMap<>();
        bare.put("name", "Alkaline");
        WaterType d = WaterTypeMapper.fromMap("alkaline", bare);
        assertEquals(0, d.getSortOrder());
        assertTrue(d.isActive());
    }

    @Test
    public void waterTypeMissingNameIsRejected() {
        assertRejected(() -> WaterTypeMapper.fromMap("x", new HashMap<>()));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void refillPriceRoundTripAndWireFormat() {
        RefillPrice p = RefillPrice.of("round5", "purified", 3000, true, recipe());
        Map<String, Object> map = RefillPriceMapper.toMap(p);
        assertEquals(3000L, map.get("price"));
        assertEquals("round5", map.get("sizeId"));
        Map<String, Object> r = (Map<String, Object>) map.get("recipe");
        assertEquals(1000L, r.get("caps"));
        assertEquals(18_900L, r.get("water_purified"));
        assertEquals(p, RefillPriceMapper.fromMap(map));
        assertEquals("round5_purified", p.getId());
    }

    @Test
    public void refillPriceMissingRecipeAndActiveDefault() {
        Map<String, Object> map = new HashMap<>();
        map.put("sizeId", "jug4");
        map.put("waterTypeId", "purified");
        map.put("price", 1000L);
        RefillPrice p = RefillPriceMapper.fromMap(map);
        assertTrue(p.isActive());
        assertTrue(p.getRecipe().isEmpty());
    }

    @Test
    public void refillPriceMissingPriceIsRejected() {
        Map<String, Object> map = new HashMap<>();
        map.put("sizeId", "jug4");
        map.put("waterTypeId", "purified");
        assertRejected(() -> RefillPriceMapper.fromMap(map));
    }

    @Test
    public void addonRoundTripAndDefaults() {
        AddonProduct a = AddonProduct.of("cap", "Cap", 500, true, 1,
                Recipe.empty().with("caps", Quantity.ofUnits(1)));
        assertEquals(a, AddonProductMapper.fromMap("cap", AddonProductMapper.toMap(a)));
        Map<String, Object> bare = new HashMap<>();
        bare.put("name", "Seal");
        bare.put("price", 300L);
        AddonProduct d = AddonProductMapper.fromMap("seal", bare);
        assertTrue(d.isActive());
        assertEquals(0, d.getSortOrder());
        assertTrue(d.getRecipe().isEmpty());
    }

    @Test
    public void recipeBadValueIsRejected() {
        Map<String, Object> bad = new HashMap<>();
        bad.put("caps", "one");
        assertRejected(() -> RecipeMapper.fromValue(bad));
        assertRejected(() -> RecipeMapper.fromValue("nope"));
    }

    @Test
    public void inventoryItemRoundTripWithTimestamp() {
        InventoryItem i = InventoryItem.of("caps", "Caps", QuantityUnit.PIECES,
                Quantity.ofUnits(97), Quantity.ofUnits(20), AT);
        Map<String, Object> map = InventoryItemMapper.toMap(i);
        assertEquals("pieces", map.get("unit"));
        assertEquals(97_000L, map.get("onHandMilli"));
        assertEquals(20_000L, map.get("reorderLevelMilli"));
        assertTrue(map.get("lastStockInAt") instanceof Timestamp);
        assertEquals(i, InventoryItemMapper.fromMap("caps", map));
    }

    @Test
    public void inventoryEditableMapNeverCarriesOnHand() {
        InventoryItem i = InventoryItem.of("caps", "Caps", QuantityUnit.PIECES,
                Quantity.ofUnits(97), Quantity.ofUnits(20), AT);
        Map<String, Object> map = InventoryItemMapper.toEditableMap(i);
        assertFalse(map.containsKey("onHandMilli"));
        assertFalse(map.containsKey("lastStockInAt"));
        assertEquals(3, map.size());
    }

    @Test
    public void inventoryMissingQuantitiesDefaultToZero() {
        Map<String, Object> map = new HashMap<>();
        map.put("name", "Purified water");
        map.put("unit", "liters");
        InventoryItem i = InventoryItemMapper.fromMap("water_purified", map);
        assertEquals(Quantity.ZERO, i.getOnHand());
        assertEquals(Quantity.ZERO, i.getReorderLevel());
        assertNull(i.getLastStockInAt());
        assertEquals(QuantityUnit.LITERS, i.getUnit());
    }

    @Test
    public void inventoryBadUnitIsRejected() {
        Map<String, Object> map = new HashMap<>();
        map.put("name", "Caps");
        map.put("unit", "gallons");
        assertRejected(() -> InventoryItemMapper.fromMap("caps", map));
        map.remove("unit");
        assertRejected(() -> InventoryItemMapper.fromMap("caps", map));
    }

    @Test
    public void stockInRoundTripWithCost() {
        StockMovement m = StockMovement.stockIn("caps", Quantity.ofUnits(100), 2500L, AT, "Delivery");
        Map<String, Object> map = StockMovementMapper.toMap(m);
        assertEquals("in", map.get("type"));
        assertEquals(100_000L, map.get("qtyMilli"));
        assertEquals(2500L, map.get("cost"));
        assertFalse(map.containsKey("reason"));
        assertEquals(m.withId("m1"), StockMovementMapper.fromMap("m1", map));
    }

    @Test
    public void adjustRoundTripEveryReason() {
        for (AdjustReason reason : AdjustReason.values()) {
            StockMovement m = StockMovement.adjust("caps", Quantity.ofUnits(3).negate(), reason,
                    "", AT);
            Map<String, Object> map = StockMovementMapper.toMap(m);
            assertEquals(reason.name().toLowerCase(java.util.Locale.ROOT), map.get("reason"));
            assertEquals(-3000L, map.get("qtyMilli"));
            assertFalse(map.containsKey("cost"));
            assertEquals(m.withId("m1"), StockMovementMapper.fromMap("m1", map));
        }
    }

    @Test
    public void saleAndVoidReversalRoundTrip() {
        StockMovement sale = StockMovement.sale("caps", Quantity.ofUnits(1), "Order 1", AT);
        Map<String, Object> saleMap = StockMovementMapper.toMap(sale);
        assertEquals("sale", saleMap.get("type"));
        assertEquals(sale.withId("a"), StockMovementMapper.fromMap("a", saleMap));
        StockMovement back = StockMovement.voidReversal("caps", Quantity.ofUnits(1), "Void", AT);
        Map<String, Object> backMap = StockMovementMapper.toMap(back);
        assertEquals("void_reversal", backMap.get("type"));
        StockMovement restored = StockMovementMapper.fromMap("b", backMap);
        assertEquals(StockMovementType.VOID_REVERSAL, restored.getType());
    }

    @Test
    public void movementBadEnumStringsAreRejected() {
        StockMovement m = StockMovement.adjust("caps", Quantity.ofUnits(1), AdjustReason.LOST, "", AT);
        Map<String, Object> badType = StockMovementMapper.toMap(m);
        badType.put("type", "transfer");
        assertRejected(() -> StockMovementMapper.fromMap("m", badType));
        Map<String, Object> badReason = StockMovementMapper.toMap(m);
        badReason.put("reason", "stolen");
        assertRejected(() -> StockMovementMapper.fromMap("m", badReason));
    }

    @Test
    public void movementMissingFieldsAreRejectedAndNoteDefaults() {
        StockMovement m = StockMovement.stockIn("caps", Quantity.ofUnits(1), null, AT, "");
        Map<String, Object> noAt = StockMovementMapper.toMap(m);
        noAt.remove("at");
        assertRejected(() -> StockMovementMapper.fromMap("m", noAt));
        Map<String, Object> noQty = StockMovementMapper.toMap(m);
        noQty.remove("qtyMilli");
        assertRejected(() -> StockMovementMapper.fromMap("m", noQty));
        Map<String, Object> noNote = StockMovementMapper.toMap(m);
        noNote.remove("note");
        assertEquals("", StockMovementMapper.fromMap("m", noNote).getNote());
    }

    @Test
    public void movementIncoherentDataIsRejectedByTheDomain() {
        // A stored adjust with no reason must not load silently.
        Map<String, Object> map = new HashMap<>();
        map.put("itemId", "caps");
        map.put("type", "adjust");
        map.put("qtyMilli", -1000L);
        map.put("at", FieldCodec.timestamp(AT));
        assertRejected(() -> StockMovementMapper.fromMap("m", map));
    }

    @Test
    public void timestampKeepsNanosecondPrecision() {
        Map<String, Object> map = new HashMap<>();
        map.put("at", FieldCodec.timestamp(AT));
        assertEquals(AT, FieldCodec.instant(map, "at"));
    }
}
