package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class RecipeTest {

    private static Map<String, Quantity> sample() {
        Map<String, Quantity> items = new HashMap<>();
        items.put("seals", Quantity.ofUnits(1));
        items.put("caps", Quantity.ofUnits(1));
        items.put("purified", Quantity.parse("18.9"));
        return items;
    }

    @Test
    public void emptyRecipeUsesNothing() {
        Recipe recipe = Recipe.empty();
        assertTrue(recipe.isEmpty());
        assertTrue(recipe.getItems().isEmpty());
        assertEquals(Quantity.ZERO, recipe.quantityOf("caps"));
    }

    @Test
    public void dropsZeroEntries() {
        Map<String, Quantity> items = sample();
        items.put("mineral", Quantity.ZERO);
        Recipe recipe = Recipe.of(items);
        assertEquals(3, recipe.getItems().size());
        assertFalse(recipe.getItems().containsKey("mineral"));
    }

    @Test
    public void rejectsNegativeQuantities() {
        Map<String, Quantity> items = new HashMap<>();
        items.put("caps", Quantity.ofUnits(-1));
        assertThrows(IllegalArgumentException.class, () -> Recipe.of(items));
    }

    @Test
    public void itemsAreSortedByKey() {
        List<String> keys = List.copyOf(Recipe.of(sample()).getItems().keySet());
        assertEquals(List.of("caps", "purified", "seals"), keys);
    }

    @Test
    public void itemsMapIsUnmodifiable() {
        Map<String, Quantity> items = Recipe.of(sample()).getItems();
        assertThrows(UnsupportedOperationException.class, () -> items.put("x", Quantity.ofUnits(1)));
    }

    @Test
    public void quantityOfAbsentItemIsZero() {
        Recipe recipe = Recipe.of(sample());
        assertEquals(Quantity.parse("18.9"), recipe.quantityOf("purified"));
        assertEquals(Quantity.ZERO, recipe.quantityOf("mineral"));
    }

    @Test
    public void withAddsReplacesAndZeroRemoves() {
        Recipe recipe = Recipe.empty().with("caps", Quantity.ofUnits(2));
        assertEquals(Quantity.ofUnits(2), recipe.quantityOf("caps"));
        assertEquals(Quantity.ofUnits(3), recipe.with("caps", Quantity.ofUnits(3)).quantityOf("caps"));
        assertTrue(recipe.with("caps", Quantity.ZERO).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> recipe.with("caps", Quantity.ofUnits(-1)));
    }

    @Test
    public void withoutRemovesItemAndKeepsRest() {
        Recipe recipe = Recipe.of(sample()).without("caps");
        assertFalse(recipe.getItems().containsKey("caps"));
        assertEquals(Quantity.ofUnits(1), recipe.quantityOf("seals"));
    }

    @Test
    public void timesScalesEveryQuantity() {
        Recipe three = Recipe.of(sample()).times(3);
        assertEquals(Quantity.ofUnits(3), three.quantityOf("caps"));
        assertEquals(Quantity.parse("56.7"), three.quantityOf("purified"));
    }

    @Test
    public void timesZeroEmptiesTheRecipeAndNegativeIsRejected() {
        assertTrue(Recipe.of(sample()).times(0).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> Recipe.of(sample()).times(-1));
    }

    @Test
    public void equalsIgnoresInsertionOrder() {
        Map<String, Quantity> reversed = new java.util.LinkedHashMap<>();
        reversed.put("purified", Quantity.parse("18.9"));
        reversed.put("caps", Quantity.ofUnits(1));
        reversed.put("seals", Quantity.ofUnits(1));
        assertEquals(Recipe.of(sample()), Recipe.of(reversed));
        assertEquals(Recipe.of(sample()).hashCode(), Recipe.of(reversed).hashCode());
    }
}
