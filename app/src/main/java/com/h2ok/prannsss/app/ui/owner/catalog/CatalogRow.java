package com.h2ok.prannsss.app.ui.owner.catalog;

import android.content.res.Resources;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.WaterType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Immutable content of one row of the Containers, Water or Add-ons list. */
public final class CatalogRow {

    private final String id;
    private final String title;
    private final String detail;
    private final boolean active;

    /**
     * Creates a row.
     *
     * @param id the id of the item the row shows
     * @param title the item name
     * @param detail the second line, empty for none
     * @param active true when the item is offered in new orders
     */
    public CatalogRow(@NonNull String id, @NonNull String title, @NonNull String detail,
            boolean active) {
        this.id = Objects.requireNonNull(id, "id");
        this.title = Objects.requireNonNull(title, "title");
        this.detail = Objects.requireNonNull(detail, "detail");
        this.active = active;
    }

    /** Returns the item id. */
    @NonNull
    public String getId() {
        return id;
    }

    /** Returns the item name. */
    @NonNull
    public String getTitle() {
        return title;
    }

    /** Returns the second line, empty for none. */
    @NonNull
    public String getDetail() {
        return detail;
    }

    /** Returns true when the item is offered in new orders. */
    public boolean isActive() {
        return active;
    }

    /**
     * Builds the rows of the Containers tab, for example "Round 5-gal · 18.9 L".
     *
     * @param catalog the catalog
     * @param resources the resources for the text
     * @return the rows in display order
     */
    @NonNull
    public static List<CatalogRow> forSizes(@NonNull Catalog catalog, @NonNull Resources resources) {
        List<CatalogRow> rows = new ArrayList<>();
        for (ContainerSize size : catalog.allSizes()) {
            String liters = size.getLiters().toPlainString();
            // A short name that already is the capacity, such as "4 L", is not repeated.
            String detail = size.getShortName().equals(liters + " L")
                    ? size.getShortName()
                    : resources.getString(R.string.catalog_row_container_detail,
                            size.getShortName(), liters);
            rows.add(new CatalogRow(size.getId(), size.getName(), detail, size.isActive()));
        }
        return rows;
    }

    /**
     * Builds the rows of the Water tab.
     *
     * @param catalog the catalog
     * @return the rows in display order
     */
    @NonNull
    public static List<CatalogRow> forWaterTypes(@NonNull Catalog catalog) {
        List<CatalogRow> rows = new ArrayList<>();
        for (WaterType type : catalog.allWaterTypes()) {
            rows.add(new CatalogRow(type.getId(), type.getName(), "", type.isActive()));
        }
        return rows;
    }

    /**
     * Builds the rows of the Add-ons tab, with the price as the second line.
     *
     * @param catalog the catalog
     * @return the rows in display order
     */
    @NonNull
    public static List<CatalogRow> forAddons(@NonNull Catalog catalog) {
        List<CatalogRow> rows = new ArrayList<>();
        for (AddonProduct addon : catalog.allAddons()) {
            rows.add(new CatalogRow(addon.getId(), addon.getName(),
                    PesoFormatter.format(addon.getPriceCentavos()), addon.isActive()));
        }
        return rows;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CatalogRow)) {
            return false;
        }
        CatalogRow other = (CatalogRow) o;
        return active == other.active && id.equals(other.id) && title.equals(other.title)
                && detail.equals(other.detail);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title, detail, active);
    }

    @NonNull
    @Override
    public String toString() {
        return "CatalogRow{" + id + ", " + title + ", " + detail + ", active=" + active + '}';
    }
}
