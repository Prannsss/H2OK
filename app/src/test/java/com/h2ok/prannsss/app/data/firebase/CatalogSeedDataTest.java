package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.RefillPrice;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class CatalogSeedDataTest {

    private final Catalog catalog = CatalogSeedData.create().getCatalog();

    @Test
    public void sizesAndTypesHaveDeterministicIds() {
        assertEquals(4, catalog.allSizes().size());
        assertEquals(18_900L, catalog.findSize("slim5").get().getLiters().getMilli());
        assertEquals(4_000L, catalog.findSize("jug4").get().getLiters().getMilli());
        assertEquals(10_000L, catalog.findSize("jug10").get().getLiters().getMilli());
        assertEquals("Round 5-gal", catalog.findSize("round5").get().getShortName());
        assertEquals(3, catalog.allWaterTypes().size());
        assertTrue(catalog.findWaterType("alkaline").isPresent());
    }

    @Test
    public void pricesMatchThePlanTable() {
        assertEquals(8, catalog.allPrices().size());
        assertEquals(3000, catalog.findPrice("round5", "purified").get().getPriceCentavos());
        assertEquals(3000, catalog.findPrice("slim5", "purified").get().getPriceCentavos());
        assertEquals(3500, catalog.findPrice("round5", "mineral").get().getPriceCentavos());
        assertEquals(3500, catalog.findPrice("slim5", "mineral").get().getPriceCentavos());
        assertEquals(4000, catalog.findPrice("round5", "alkaline").get().getPriceCentavos());
        assertEquals(4000, catalog.findPrice("slim5", "alkaline").get().getPriceCentavos());
        assertEquals(1000, catalog.findPrice("jug4", "purified").get().getPriceCentavos());
        assertEquals(1800, catalog.findPrice("jug10", "purified").get().getPriceCentavos());
        assertTrue(!catalog.isOffered("jug4", "mineral"));
    }

    @Test
    public void gallonRecipeUsesCapSealAndWater() {
        RefillPrice p = catalog.findPrice("slim5", "mineral").get();
        assertEquals(Quantity.ofUnits(1), p.getRecipe().quantityOf("caps"));
        assertEquals(Quantity.ofUnits(1), p.getRecipe().quantityOf("seals"));
        assertEquals(Quantity.ofMilli(18_900), p.getRecipe().quantityOf("water_mineral"));
        assertEquals(Quantity.ofUnits(10),
                catalog.findPrice("jug10", "purified").get().getRecipe()
                        .quantityOf("water_purified"));
    }

    @Test
    public void addonsMatchThePlan() {
        assertEquals(20_000, catalog.findAddon("newContainer5").get().getPriceCentavos());
        assertEquals(Quantity.ofUnits(1),
                catalog.findAddon("newContainer5").get().getRecipe().quantityOf("containers5"));
        assertEquals(500, catalog.findAddon("cap").get().getPriceCentavos());
        assertEquals(Quantity.ofUnits(1),
                catalog.findAddon("cap").get().getRecipe().quantityOf("caps"));
    }

    @Test
    public void everyRecipeItemExistsInTheSeededInventoryAtZero() {
        Set<String> ids = new HashSet<>();
        for (InventoryItem i : CatalogSeedData.create().getItems()) {
            ids.add(i.getId());
            assertTrue(i.getOnHand().isZero());
            assertTrue(i.getReorderLevel().isZero());
        }
        assertEquals(7, ids.size());
        for (RefillPrice p : catalog.allPrices()) {
            assertTrue(ids.containsAll(p.getRecipe().getItems().keySet()));
        }
        catalog.allAddons().forEach(a ->
                assertTrue(ids.containsAll(a.getRecipe().getItems().keySet())));
    }
}
