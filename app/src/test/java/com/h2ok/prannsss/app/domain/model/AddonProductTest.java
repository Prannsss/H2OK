package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AddonProductTest {

    private static AddonProduct cap() {
        return AddonProduct.of("cap", "Cap", 500L, true, 2, Recipe.empty().with("caps", Quantity.ofUnits(1)));
    }

    @Test
    public void keepsFields() {
        AddonProduct cap = cap();
        assertEquals("cap", cap.getId());
        assertEquals("Cap", cap.getName());
        assertEquals(500L, cap.getPriceCentavos());
        assertTrue(cap.isActive());
        assertEquals(2, cap.getSortOrder());
        assertEquals(Quantity.ofUnits(1), cap.getRecipe().quantityOf("caps"));
    }

    @Test
    public void trimsName() {
        assertEquals("New 5-gal container", AddonProduct.of("c", "  New 5-gal container ", 20_000L, true, 1,
                Recipe.empty()).getName());
    }

    @Test
    public void rejectsNegativePriceAndBadNames() {
        assertThrows(IllegalArgumentException.class,
                () -> AddonProduct.of("cap", "Cap", -1L, true, 0, Recipe.empty()));
        assertThrows(IllegalArgumentException.class,
                () -> AddonProduct.of("cap", " ", 1L, true, 0, Recipe.empty()));
        assertThrows(IllegalArgumentException.class,
                () -> AddonProduct.of("cap", "x".repeat(41), 1L, true, 0, Recipe.empty()));
    }

    @Test
    public void withersChangeOneFieldOnly() {
        AddonProduct cap = cap();
        assertEquals(600L, cap.withPrice(600L).getPriceCentavos());
        assertFalse(cap.withActive(false).isActive());
        assertEquals(9, cap.withSortOrder(9).getSortOrder());
        assertTrue(cap.withRecipe(Recipe.empty()).getRecipe().isEmpty());
        assertEquals("Cap", cap.withActive(false).getName());
        assertEquals(500L, cap.getPriceCentavos());
    }

    @Test
    public void equalsAndHashCode() {
        assertEquals(cap(), cap());
        assertEquals(cap().hashCode(), cap().hashCode());
        assertFalse(cap().equals(cap().withSortOrder(3)));
    }
}
