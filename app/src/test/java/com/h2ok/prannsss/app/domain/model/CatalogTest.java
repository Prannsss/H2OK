package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.Test;

public class CatalogTest {

    private static final Recipe NO_STOCK = Recipe.empty();

    private static ContainerSize size(String id, String name, int order, boolean active) {
        return ContainerSize.of(id, name, id, Quantity.ofUnits(5), "", order, active);
    }

    private static RefillPrice price(String size, String type, long centavos, boolean active) {
        return RefillPrice.of(size, type, centavos, active, NO_STOCK);
    }

    private static Catalog sample() {
        return Catalog.of(
                List.of(size("slim5", "Slim 5-gal", 2, true),
                        size("round5", "Round 5-gal", 1, true),
                        size("jug4", "4 L jug", 3, false)),
                List.of(WaterType.of("mineral", "Mineral", 2, true),
                        WaterType.of("purified", "Purified", 1, true),
                        WaterType.of("alkaline", "Alkaline", 3, false)),
                List.of(price("round5", "purified", 3_000L, true),
                        price("slim5", "purified", 3_000L, true),
                        price("round5", "mineral", 3_500L, false),
                        price("jug4", "purified", 1_000L, true),
                        price("round5", "alkaline", 4_000L, true)),
                List.of(AddonProduct.of("seal", "Seal", 300L, true, 2, NO_STOCK),
                        AddonProduct.of("cap", "Cap", 500L, true, 1, NO_STOCK),
                        AddonProduct.of("old", "Old part", 100L, false, 3, NO_STOCK)));
    }

    @Test
    public void activeSizesAreSortedAndExcludeInactive() {
        List<String> names = sample().activeSizes().stream().map(ContainerSize::getName).toList();
        assertEquals(List.of("Round 5-gal", "Slim 5-gal"), names);
    }

    @Test
    public void activeWaterTypesAreSortedAndExcludeInactive() {
        List<String> names = sample().activeWaterTypes().stream().map(WaterType::getName).toList();
        assertEquals(List.of("Purified", "Mineral"), names);
    }

    @Test
    public void activeAddonsAreSortedAndExcludeInactive() {
        List<String> ids = sample().activeAddons().stream().map(AddonProduct::getId).toList();
        assertEquals(List.of("cap", "seal"), ids);
    }

    @Test
    public void allListsKeepInactiveItems() {
        Catalog catalog = sample();
        assertEquals(3, catalog.allSizes().size());
        assertEquals(3, catalog.allWaterTypes().size());
        assertEquals(5, catalog.allPrices().size());
        assertEquals(3, catalog.allAddons().size());
    }

    @Test
    public void sortingFallsBackToNameWhenSortOrderIsEqual() {
        Catalog catalog = Catalog.of(
                List.of(size("b", "Beta", 1, true), size("a", "Alpha", 1, true)),
                List.of(), List.of(), List.of());
        assertEquals(List.of("Alpha", "Beta"),
                catalog.allSizes().stream().map(ContainerSize::getName).toList());
    }

    @Test
    public void priceIsFoundWhenPriceSizeAndTypeAreActive() {
        Optional<RefillPrice> found = sample().findPrice("round5", "purified");
        assertTrue(found.isPresent());
        assertEquals(3_000L, found.get().getPriceCentavos());
    }

    @Test
    public void notOfferedPriceIsHidden() {
        assertFalse(sample().findPrice("round5", "mineral").isPresent());
        assertFalse(sample().isOffered("round5", "mineral"));
    }

    @Test
    public void inactiveSizeHidesItsPrices() {
        assertFalse(sample().findPrice("jug4", "purified").isPresent());
        assertFalse(sample().isOffered("jug4", "purified"));
    }

    @Test
    public void inactiveWaterTypeHidesItsPrices() {
        assertFalse(sample().findPrice("round5", "alkaline").isPresent());
    }

    @Test
    public void unknownPairIsNotOffered() {
        assertFalse(sample().findPrice("nope", "purified").isPresent());
        assertFalse(sample().isOffered("round5", "nope"));
        assertTrue(sample().isOffered("slim5", "purified"));
    }

    @Test
    public void findsItemsInAnyState() {
        Catalog catalog = sample();
        assertEquals("jug4", catalog.findSize("jug4").map(ContainerSize::getId).orElse(""));
        assertEquals("alkaline", catalog.findWaterType("alkaline").map(WaterType::getId).orElse(""));
        assertEquals("old", catalog.findAddon("old").map(AddonProduct::getId).orElse(""));
        assertFalse(catalog.findSize("missing").isPresent());
        assertFalse(catalog.findWaterType("missing").isPresent());
        assertFalse(catalog.findAddon("missing").isPresent());
    }

    @Test
    public void duplicateIdsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> Catalog.of(
                List.of(size("a", "One", 1, true), size("a", "Two", 2, true)),
                List.of(), List.of(), List.of()));
    }

    @Test
    public void listsAreUnmodifiable() {
        assertThrows(UnsupportedOperationException.class, () -> sample().activeSizes().clear());
        assertThrows(UnsupportedOperationException.class, () -> sample().allPrices().clear());
    }

    @Test
    public void listsAreCopiedFromTheInput() {
        List<ContainerSize> input = new java.util.ArrayList<>(List.of(size("a", "One", 1, true)));
        Catalog catalog = Catalog.of(input, List.of(), List.of(), List.of());
        input.clear();
        assertEquals(1, catalog.allSizes().size());
    }
}
