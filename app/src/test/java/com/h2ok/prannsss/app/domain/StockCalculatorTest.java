package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.Recipe;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class StockCalculatorTest {

    private final StockCalculator calculator = new StockCalculator();

    @Test
    public void threeRoundPurifiedPlusCap_usesCapsSealsAndWater() {
        Map<String, Quantity> used = calculator.stockUsed(SeedCatalog.catalog(),
                List.of(CartLine.refill("round5", "purified", 3), CartLine.addon("cap", 1)));
        assertEquals(Quantity.ofUnits(4), used.get("caps"));
        assertEquals(Quantity.ofUnits(3), used.get("seals"));
        assertEquals(Quantity.parse("56.7"), used.get("water_purified"));
        assertEquals(3, used.size());
    }

    @Test
    public void result_isSortedByItemIdAndUnmodifiable() {
        Map<String, Quantity> used = calculator.stockUsed(SeedCatalog.catalog(),
                List.of(CartLine.refill("slim5", "mineral", 1)));
        assertEquals(List.of("caps", "seals", "water_mineral"), new ArrayList<>(used.keySet()));
        assertThrows(UnsupportedOperationException.class, () -> used.put("x", Quantity.ZERO));
    }

    @Test
    public void emptyRecipe_contributesNothing() {
        AddonProduct emptyCap = AddonProduct.of("cap", "Cap", 500L, true, 0, Recipe.empty());
        Catalog c = Catalog.of(SeedCatalog.sizes(), SeedCatalog.types(), SeedCatalog.prices(),
                SeedCatalog.replace(SeedCatalog.addons(), a -> a.getId().equals("cap"), emptyCap));
        assertTrue(calculator.stockUsed(c, List.of(CartLine.addon("cap", 5))).isEmpty());
    }

    @Test
    public void emptyCart_usesNothing() {
        assertTrue(calculator.stockUsed(SeedCatalog.catalog(), List.of()).isEmpty());
    }

    @Test
    public void notOfferedLines_throw() {
        Catalog c = SeedCatalog.catalog();
        assertThrows(NotOfferedException.class,
                () -> calculator.stockUsed(c, List.of(CartLine.refill("jug4", "alkaline", 1))));
        assertThrows(NotOfferedException.class,
                () -> calculator.stockUsed(c, List.of(CartLine.addon("ghost", 1))));
        AddonProduct off = SeedCatalog.addons().get(0).withActive(false);
        Catalog inactive = Catalog.of(SeedCatalog.sizes(), SeedCatalog.types(), SeedCatalog.prices(),
                SeedCatalog.replace(SeedCatalog.addons(), a -> a.getId().equals("cap"), off));
        assertThrows(NotOfferedException.class,
                () -> calculator.stockUsed(inactive, List.of(CartLine.addon("cap", 1))));
    }
}
