package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.domain.model.Recipe;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;

import java.util.ArrayList;
import java.util.List;

/** The starter catalog and inventory items created once for a new station (plan section 3). */
public final class CatalogSeedData {

    /** Id of the round 5-gallon size. */
    public static final String ROUND5 = "round5";
    /** Id of the slim 5-gallon size. */
    public static final String SLIM5 = "slim5";
    /** Id of the 4 L jug size. */
    public static final String JUG4 = "jug4";
    /** Id of the 10 L jug size. */
    public static final String JUG10 = "jug10";
    /** Id of purified water. */
    public static final String PURIFIED = "purified";
    /** Id of mineral water. */
    public static final String MINERAL = "mineral";
    /** Id of alkaline water. */
    public static final String ALKALINE = "alkaline";
    /** Id of the new-container add-on. */
    public static final String ADDON_NEW_CONTAINER = "newContainer5";
    /** Id of the cap add-on. */
    public static final String ADDON_CAP = "cap";
    /** Inventory id of caps. */
    public static final String ITEM_CAPS = "caps";
    /** Inventory id of seals. */
    public static final String ITEM_SEALS = "seals";
    /** Inventory id of new 5-gallon containers. */
    public static final String ITEM_CONTAINERS5 = "containers5";
    /** Inventory id of filters. */
    public static final String ITEM_FILTERS = "filters";

    private static final long GALLON_MILLI = 18_900L;
    private static final long PRICE_PURIFIED = 3_000L;
    private static final long PRICE_MINERAL = 3_500L;
    private static final long PRICE_ALKALINE = 4_000L;
    private static final long PRICE_JUG4 = 1_000L;
    private static final long PRICE_JUG10 = 1_800L;
    private static final long PRICE_NEW_CONTAINER = 20_000L;
    private static final long PRICE_CAP = 500L;

    private final Catalog catalog;
    private final List<InventoryItem> items;

    private CatalogSeedData(Catalog catalog, List<InventoryItem> items) {
        this.catalog = catalog;
        this.items = List.copyOf(items);
    }

    /**
     * Builds the starter data.
     *
     * @return the seed
     */
    @NonNull
    public static CatalogSeedData create() {
        List<ContainerSize> sizes = List.of(
                ContainerSize.of(ROUND5, "Round 5-gallon", "Round 5-gal",
                        Quantity.ofMilli(GALLON_MILLI), ROUND5, 0, true),
                ContainerSize.of(SLIM5, "Slim 5-gallon", "Slim 5-gal",
                        Quantity.ofMilli(GALLON_MILLI), SLIM5, 1, true),
                ContainerSize.of(JUG4, "4 L jug", "4 L", Quantity.ofUnits(4), JUG4, 2, true),
                ContainerSize.of(JUG10, "10 L jug", "10 L", Quantity.ofUnits(10), JUG10, 3, true));
        List<WaterType> types = List.of(
                WaterType.of(PURIFIED, "Purified", 0, true),
                WaterType.of(MINERAL, "Mineral", 1, true),
                WaterType.of(ALKALINE, "Alkaline", 2, true));
        List<RefillPrice> prices = new ArrayList<>();
        for (String size : List.of(ROUND5, SLIM5)) {
            prices.add(gallonPrice(size, PURIFIED, PRICE_PURIFIED));
            prices.add(gallonPrice(size, MINERAL, PRICE_MINERAL));
            prices.add(gallonPrice(size, ALKALINE, PRICE_ALKALINE));
        }
        prices.add(RefillPrice.of(JUG4, PURIFIED, PRICE_JUG4, true,
                Recipe.empty().with(waterItem(PURIFIED), Quantity.ofUnits(4))));
        prices.add(RefillPrice.of(JUG10, PURIFIED, PRICE_JUG10, true,
                Recipe.empty().with(waterItem(PURIFIED), Quantity.ofUnits(10))));
        List<AddonProduct> addons = List.of(
                AddonProduct.of(ADDON_NEW_CONTAINER, "New 5-gal container", PRICE_NEW_CONTAINER,
                        true, 0, Recipe.empty().with(ITEM_CONTAINERS5, Quantity.ofUnits(1))),
                AddonProduct.of(ADDON_CAP, "Cap", PRICE_CAP, true, 1,
                        Recipe.empty().with(ITEM_CAPS, Quantity.ofUnits(1))));
        List<InventoryItem> items = List.of(
                liters(waterItem(PURIFIED), "Purified water"),
                liters(waterItem(MINERAL), "Mineral water"),
                liters(waterItem(ALKALINE), "Alkaline water"),
                pieces(ITEM_CAPS, "Caps"),
                pieces(ITEM_SEALS, "Seals"),
                pieces(ITEM_CONTAINERS5, "New 5-gal containers"),
                pieces(ITEM_FILTERS, "Filters"));
        return new CatalogSeedData(Catalog.of(sizes, types, prices, addons), items);
    }

    /**
     * Returns the inventory item id that tracks the water of a type.
     *
     * @param waterTypeId the water type id
     * @return the item id, for example {@code water_purified}
     */
    @NonNull
    public static String waterItem(@NonNull String waterTypeId) {
        return "water_" + waterTypeId;
    }

    private static RefillPrice gallonPrice(String sizeId, String typeId, long centavos) {
        Recipe recipe = Recipe.empty()
                .with(ITEM_CAPS, Quantity.ofUnits(1))
                .with(ITEM_SEALS, Quantity.ofUnits(1))
                .with(waterItem(typeId), Quantity.ofMilli(GALLON_MILLI));
        return RefillPrice.of(sizeId, typeId, centavos, true, recipe);
    }

    private static InventoryItem liters(String id, String name) {
        return InventoryItem.of(id, name, QuantityUnit.LITERS, Quantity.ZERO, Quantity.ZERO, null);
    }

    private static InventoryItem pieces(String id, String name) {
        return InventoryItem.of(id, name, QuantityUnit.PIECES, Quantity.ZERO, Quantity.ZERO, null);
    }

    /**
     * Returns the seeded catalog.
     *
     * @return sizes, water types, prices and add-ons
     */
    @NonNull
    public Catalog getCatalog() {
        return catalog;
    }

    /**
     * Returns the seeded inventory items, all with nothing on hand.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<InventoryItem> getItems() {
        return items;
    }
}
