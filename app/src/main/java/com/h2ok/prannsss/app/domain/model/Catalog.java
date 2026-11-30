package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * An immutable snapshot of everything the station sells: container sizes, water types, refill
 * prices and add-ons. Lists are sorted by sort order, then name. Build one with {@link #of}.
 */
public final class Catalog {

    private static final Comparator<ContainerSize> SIZE_ORDER =
            Comparator.comparingInt(ContainerSize::getSortOrder).thenComparing(ContainerSize::getName);
    private static final Comparator<WaterType> TYPE_ORDER =
            Comparator.comparingInt(WaterType::getSortOrder).thenComparing(WaterType::getName);
    private static final Comparator<AddonProduct> ADDON_ORDER =
            Comparator.comparingInt(AddonProduct::getSortOrder).thenComparing(AddonProduct::getName);
    private static final Comparator<RefillPrice> PRICE_ORDER = Comparator.comparing(RefillPrice::getId);

    private final List<ContainerSize> sizes;
    private final List<WaterType> waterTypes;
    private final List<RefillPrice> prices;
    private final List<AddonProduct> addons;
    private final Map<String, ContainerSize> sizesById;
    private final Map<String, WaterType> waterTypesById;
    private final Map<String, RefillPrice> pricesById;
    private final Map<String, AddonProduct> addonsById;

    private Catalog(List<ContainerSize> sizes, List<WaterType> waterTypes, List<RefillPrice> prices,
            List<AddonProduct> addons) {
        this.sizes = sorted(sizes, SIZE_ORDER);
        this.waterTypes = sorted(waterTypes, TYPE_ORDER);
        this.prices = sorted(prices, PRICE_ORDER);
        this.addons = sorted(addons, ADDON_ORDER);
        this.sizesById = indexById(this.sizes, ContainerSize::getId, "container size");
        this.waterTypesById = indexById(this.waterTypes, WaterType::getId, "water type");
        this.pricesById = indexById(this.prices, RefillPrice::getId, "refill price");
        this.addonsById = indexById(this.addons, AddonProduct::getId, "add-on");
    }

    /**
     * Creates a snapshot. The lists are copied.
     *
     * @param sizes the container sizes, required, active or not
     * @param waterTypes the water types, required, active or not
     * @param prices the refill prices, required
     * @param addons the add-on products, required
     * @return the snapshot
     * @throws IllegalArgumentException if two items of one kind share an id
     */
    @NonNull
    public static Catalog of(@NonNull List<ContainerSize> sizes, @NonNull List<WaterType> waterTypes,
            @NonNull List<RefillPrice> prices, @NonNull List<AddonProduct> addons) {
        return new Catalog(Objects.requireNonNull(sizes, "sizes"),
                Objects.requireNonNull(waterTypes, "waterTypes"),
                Objects.requireNonNull(prices, "prices"),
                Objects.requireNonNull(addons, "addons"));
    }

    /**
     * Returns the container sizes that are active.
     *
     * @return an unmodifiable list in list order
     */
    @NonNull
    public List<ContainerSize> activeSizes() {
        return filtered(sizes, ContainerSize::isActive);
    }

    /**
     * Returns the water types that are active.
     *
     * @return an unmodifiable list in list order
     */
    @NonNull
    public List<WaterType> activeWaterTypes() {
        return filtered(waterTypes, WaterType::isActive);
    }

    /**
     * Returns the add-on products that are active.
     *
     * @return an unmodifiable list in list order
     */
    @NonNull
    public List<AddonProduct> activeAddons() {
        return filtered(addons, AddonProduct::isActive);
    }

    /**
     * Returns every container size, active or not.
     *
     * @return an unmodifiable list in list order
     */
    @NonNull
    public List<ContainerSize> allSizes() {
        return sizes;
    }

    /**
     * Returns every water type, active or not.
     *
     * @return an unmodifiable list in list order
     */
    @NonNull
    public List<WaterType> allWaterTypes() {
        return waterTypes;
    }

    /**
     * Returns every refill price, offered or not.
     *
     * @return an unmodifiable list sorted by id
     */
    @NonNull
    public List<RefillPrice> allPrices() {
        return prices;
    }

    /**
     * Returns every add-on product, active or not.
     *
     * @return an unmodifiable list in list order
     */
    @NonNull
    public List<AddonProduct> allAddons() {
        return addons;
    }

    /**
     * Returns the price of a size and water type, but only when it can be sold: the price is
     * active, and both the size and the water type are active.
     *
     * @param sizeId the container size id, required
     * @param typeId the water type id, required
     * @return the price, or empty when the pair is not offered
     */
    @NonNull
    public Optional<RefillPrice> findPrice(@NonNull String sizeId, @NonNull String typeId) {
        RefillPrice price = pricesById.get(RefillPrice.idFor(sizeId, typeId));
        if (price == null || !price.isActive()) {
            return Optional.empty();
        }
        boolean sizeActive = findSize(sizeId).map(ContainerSize::isActive).orElse(false);
        boolean typeActive = findWaterType(typeId).map(WaterType::isActive).orElse(false);
        return sizeActive && typeActive ? Optional.of(price) : Optional.empty();
    }

    /**
     * Tells whether a size and water type can be sold now.
     *
     * @param sizeId the container size id, required
     * @param typeId the water type id, required
     * @return true when {@link #findPrice} finds a price
     */
    public boolean isOffered(@NonNull String sizeId, @NonNull String typeId) {
        return findPrice(sizeId, typeId).isPresent();
    }

    /**
     * Finds a container size in any state.
     *
     * @param id the id, required
     * @return the size, or empty if unknown
     */
    @NonNull
    public Optional<ContainerSize> findSize(@NonNull String id) {
        return Optional.ofNullable(sizesById.get(Objects.requireNonNull(id, "id")));
    }

    /**
     * Finds a water type in any state.
     *
     * @param id the id, required
     * @return the water type, or empty if unknown
     */
    @NonNull
    public Optional<WaterType> findWaterType(@NonNull String id) {
        return Optional.ofNullable(waterTypesById.get(Objects.requireNonNull(id, "id")));
    }

    /**
     * Finds an add-on product in any state.
     *
     * @param id the id, required
     * @return the add-on, or empty if unknown
     */
    @NonNull
    public Optional<AddonProduct> findAddon(@NonNull String id) {
        return Optional.ofNullable(addonsById.get(Objects.requireNonNull(id, "id")));
    }

    private static <T> List<T> sorted(List<T> items, Comparator<? super T> order) {
        return items.stream().sorted(order).collect(Collectors.collectingAndThen(Collectors.toList(), List::copyOf));
    }

    private static <T> List<T> filtered(List<T> items, Predicate<? super T> keep) {
        return items.stream().filter(keep).collect(Collectors.collectingAndThen(Collectors.toList(), List::copyOf));
    }

    private static <T> Map<String, T> indexById(List<T> items, Function<T, String> idOf, String kind) {
        Map<String, T> index = new HashMap<>();
        for (T item : items) {
            String id = idOf.apply(item);
            if (index.put(id, item) != null) {
                throw new IllegalArgumentException("Duplicate " + kind + " id: " + id);
            }
        }
        return Collections.unmodifiableMap(index);
    }
}
