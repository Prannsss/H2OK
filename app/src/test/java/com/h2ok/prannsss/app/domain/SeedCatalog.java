package com.h2ok.prannsss.app.domain;

import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.Recipe;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Test helper: the Stage 2 seed catalog from the plan, with hooks to tweak parts of it. */
public final class SeedCatalog {

    public static final String ROUND5 = "round5";
    public static final String SLIM5 = "slim5";
    public static final String JUG4 = "jug4";
    public static final String JUG10 = "jug10";
    public static final String PURIFIED = "purified";
    public static final String MINERAL = "mineral";
    public static final String ALKALINE = "alkaline";
    public static final String CAP = "cap";
    public static final String NEW_CONTAINER = "newContainer5";

    public static final String ITEM_CAPS = "caps";
    public static final String ITEM_SEALS = "seals";
    public static final String ITEM_NEW_CONTAINERS = "containers5";
    public static final String ITEM_PURIFIED = "water_purified";
    public static final String ITEM_MINERAL = "water_mineral";
    public static final String ITEM_ALKALINE = "water_alkaline";

    private SeedCatalog() {
    }

    public static Fees fees() {
        return Fees.of(1_000L, 1_000L, 15_000L);
    }

    public static Catalog catalog() {
        return Catalog.of(sizes(), types(), prices(), addons());
    }

    public static List<ContainerSize> sizes() {
        return new ArrayList<>(List.of(
                ContainerSize.of(ROUND5, "Round 5-gal", "Round 5-gal", Quantity.parse("18.9"), "round5", 0, true),
                ContainerSize.of(SLIM5, "Slim 5-gal", "Slim 5-gal", Quantity.parse("18.9"), "slim5", 1, true),
                ContainerSize.of(JUG4, "4 L jug", "4 L", Quantity.parse("4"), "jug", 2, true),
                ContainerSize.of(JUG10, "10 L jug", "10 L", Quantity.parse("10"), "jug", 3, true)));
    }

    public static List<WaterType> types() {
        return new ArrayList<>(List.of(
                WaterType.of(PURIFIED, "Purified", 0, true),
                WaterType.of(MINERAL, "Mineral", 1, true),
                WaterType.of(ALKALINE, "Alkaline", 2, true)));
    }

    public static List<RefillPrice> prices() {
        List<RefillPrice> list = new ArrayList<>();
        for (String size : new String[] {ROUND5, SLIM5}) {
            list.add(gallon(size, PURIFIED, 3_000L, ITEM_PURIFIED));
            list.add(gallon(size, MINERAL, 3_500L, ITEM_MINERAL));
            list.add(gallon(size, ALKALINE, 4_000L, ITEM_ALKALINE));
        }
        list.add(RefillPrice.of(JUG4, PURIFIED, 1_000L, true, water(ITEM_PURIFIED, "4")));
        list.add(RefillPrice.of(JUG10, PURIFIED, 1_800L, true, water(ITEM_PURIFIED, "10")));
        return list;
    }

    public static List<AddonProduct> addons() {
        return new ArrayList<>(List.of(
                AddonProduct.of(CAP, "Cap", 500L, true, 0, Recipe.of(Map.of(ITEM_CAPS, Quantity.ofUnits(1)))),
                AddonProduct.of(NEW_CONTAINER, "New 5-gal container", 20_000L, true, 1,
                        Recipe.of(Map.of(ITEM_NEW_CONTAINERS, Quantity.ofUnits(1))))));
    }

    /** Replaces the element whose id matches, or fails. */
    public static <T> List<T> replace(List<T> list, java.util.function.Predicate<T> match, T replacement) {
        List<T> copy = new ArrayList<>(list);
        for (int i = 0; i < copy.size(); i++) {
            if (match.test(copy.get(i))) {
                copy.set(i, replacement);
                return copy;
            }
        }
        throw new IllegalStateException("no element matched");
    }

    public static RefillPrice price(String sizeId, String typeId) {
        return prices().stream().filter(p -> p.getId().equals(RefillPrice.idFor(sizeId, typeId)))
                .findFirst().orElseThrow();
    }

    private static RefillPrice gallon(String sizeId, String typeId, long centavos, String waterItem) {
        Map<String, Quantity> items = new LinkedHashMap<>();
        items.put(ITEM_CAPS, Quantity.ofUnits(1));
        items.put(ITEM_SEALS, Quantity.ofUnits(1));
        items.put(waterItem, Quantity.parse("18.9"));
        return RefillPrice.of(sizeId, typeId, centavos, true, Recipe.of(items));
    }

    private static Recipe water(String waterItem, String liters) {
        return Recipe.of(Map.of(waterItem, Quantity.parse(liters)));
    }
}
