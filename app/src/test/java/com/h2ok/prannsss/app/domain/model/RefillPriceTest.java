package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RefillPriceTest {

    private static RefillPrice purified() {
        return RefillPrice.of("round5", "purified", 3_000L, true, Recipe.empty().with("caps", Quantity.ofUnits(1)));
    }

    @Test
    public void idIsSizeAndTypeJoinedByUnderscore() {
        assertEquals("round5_purified", purified().getId());
        assertEquals("slim5_mineral", RefillPrice.idFor("slim5", "mineral"));
    }

    @Test
    public void keepsFields() {
        RefillPrice price = purified();
        assertEquals("round5", price.getSizeId());
        assertEquals("purified", price.getWaterTypeId());
        assertEquals(3_000L, price.getPriceCentavos());
        assertTrue(price.isActive());
        assertEquals(Quantity.ofUnits(1), price.getRecipe().quantityOf("caps"));
    }

    @Test
    public void rejectsNegativePriceAndBlankIds() {
        assertThrows(IllegalArgumentException.class,
                () -> RefillPrice.of("round5", "purified", -1L, true, Recipe.empty()));
        assertThrows(IllegalArgumentException.class,
                () -> RefillPrice.of(" ", "purified", 100L, true, Recipe.empty()));
    }

    @Test
    public void zeroPriceIsAllowed() {
        assertEquals(0L, RefillPrice.of("round5", "purified", 0L, true, Recipe.empty()).getPriceCentavos());
    }

    @Test
    public void withersChangeOneFieldOnly() {
        RefillPrice price = purified();
        assertEquals(3_200L, price.withPrice(3_200L).getPriceCentavos());
        assertFalse(price.withActive(false).isActive());
        assertEquals(Recipe.empty(), price.withRecipe(Recipe.empty()).getRecipe());
        assertEquals("round5_purified", price.withPrice(1L).getId());
        assertEquals(3_000L, price.getPriceCentavos());
    }

    @Test
    public void equalsAndHashCode() {
        assertEquals(purified(), purified());
        assertEquals(purified().hashCode(), purified().hashCode());
        assertFalse(purified().equals(purified().withActive(false)));
    }
}
