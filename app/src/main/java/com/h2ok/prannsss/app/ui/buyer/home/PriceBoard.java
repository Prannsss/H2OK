package com.h2ok.prannsss.app.ui.buyer.home;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * What the "Today's prices" card shows: for each offered container size the water types it can be
 * ordered in with their prices, then the add-ons. Immutable; built from the live catalog.
 */
public final class PriceBoard {

    /** One water type of a size with its price. */
    public static final class TypePrice {
        private final String typeName;
        private final long priceCentavos;

        private TypePrice(String typeName, long priceCentavos) {
            this.typeName = typeName;
            this.priceCentavos = priceCentavos;
        }

        /**
         * Returns the water type name.
         *
         * @return the name
         */
        @NonNull
        public String getTypeName() {
            return typeName;
        }

        /**
         * Returns the price in centavos.
         *
         * @return the price
         */
        public long getPriceCentavos() {
            return priceCentavos;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof TypePrice)) {
                return false;
            }
            TypePrice other = (TypePrice) o;
            return priceCentavos == other.priceCentavos && typeName.equals(other.typeName);
        }

        @Override
        public int hashCode() {
            return Objects.hash(typeName, priceCentavos);
        }

        @Override
        public String toString() {
            return typeName + " " + priceCentavos;
        }
    }

    /** One container size with the prices of the water types it is offered in. */
    public static final class SizeRow {
        private final String sizeName;
        private final List<TypePrice> prices;

        private SizeRow(String sizeName, List<TypePrice> prices) {
            this.sizeName = sizeName;
            this.prices = List.copyOf(prices);
        }

        /**
         * Returns the size name.
         *
         * @return the name
         */
        @NonNull
        public String getSizeName() {
            return sizeName;
        }

        /**
         * Returns the offered water types, in catalog order.
         *
         * @return an unmodifiable list, never empty
         */
        @NonNull
        public List<TypePrice> getPrices() {
            return prices;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof SizeRow)) {
                return false;
            }
            SizeRow other = (SizeRow) o;
            return sizeName.equals(other.sizeName) && prices.equals(other.prices);
        }

        @Override
        public int hashCode() {
            return Objects.hash(sizeName, prices);
        }

        @Override
        public String toString() {
            return sizeName + " " + prices;
        }
    }

    /** One add-on with its price. */
    public static final class AddonRow {
        private final String name;
        private final long priceCentavos;

        private AddonRow(String name, long priceCentavos) {
            this.name = name;
            this.priceCentavos = priceCentavos;
        }

        /**
         * Returns the add-on name.
         *
         * @return the name
         */
        @NonNull
        public String getName() {
            return name;
        }

        /**
         * Returns the price in centavos.
         *
         * @return the price
         */
        public long getPriceCentavos() {
            return priceCentavos;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof AddonRow)) {
                return false;
            }
            AddonRow other = (AddonRow) o;
            return priceCentavos == other.priceCentavos && name.equals(other.name);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, priceCentavos);
        }

        @Override
        public String toString() {
            return name + " " + priceCentavos;
        }
    }

    private final List<SizeRow> sizes;
    private final List<AddonRow> addons;

    private PriceBoard(List<SizeRow> sizes, List<AddonRow> addons) {
        this.sizes = List.copyOf(sizes);
        this.addons = List.copyOf(addons);
    }

    /**
     * Builds the board from a catalog; only offered sizes, water types and add-ons appear.
     *
     * @param catalog the live catalog, required
     * @return the board
     */
    @NonNull
    public static PriceBoard from(@NonNull Catalog catalog) {
        Objects.requireNonNull(catalog, "catalog");
        List<SizeRow> sizes = new ArrayList<>();
        for (ContainerSize size : catalog.activeSizes()) {
            List<TypePrice> prices = new ArrayList<>();
            for (WaterType type : catalog.activeWaterTypes()) {
                RefillPrice price = catalog.findPrice(size.getId(), type.getId()).orElse(null);
                if (price != null) {
                    prices.add(new TypePrice(type.getName(), price.getPriceCentavos()));
                }
            }
            if (!prices.isEmpty()) {
                sizes.add(new SizeRow(size.getName(), prices));
            }
        }
        List<AddonRow> addons = new ArrayList<>();
        for (AddonProduct addon : catalog.activeAddons()) {
            addons.add(new AddonRow(addon.getName(), addon.getPriceCentavos()));
        }
        return new PriceBoard(sizes, addons);
    }

    /**
     * Returns the offered sizes with their prices.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<SizeRow> getSizes() {
        return sizes;
    }

    /**
     * Returns the offered add-ons.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<AddonRow> getAddons() {
        return addons;
    }

    /**
     * Tells whether there is nothing to show.
     *
     * @return true when no size and no add-on is offered
     */
    public boolean isEmpty() {
        return sizes.isEmpty() && addons.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PriceBoard)) {
            return false;
        }
        PriceBoard other = (PriceBoard) o;
        return sizes.equals(other.sizes) && addons.equals(other.addons);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sizes, addons);
    }

    @NonNull
    @Override
    public String toString() {
        return "PriceBoard{" + sizes + ", " + addons + '}';
    }
}
