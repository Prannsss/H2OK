package com.h2ok.prannsss.app.ui.owner.catalog;

import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;

/** The tabs of the Catalog &amp; prices screen, in display order. */
public enum CatalogTab {
    /** Container sizes. */
    CONTAINERS(R.string.catalog_tab_containers, R.string.catalog_fab_add_size),
    /** Water types. */
    WATER(R.string.catalog_tab_water, R.string.catalog_fab_add_water),
    /** The size by water type price grid. */
    PRICES(R.string.catalog_tab_prices, 0),
    /** Add-on products. */
    ADDONS(R.string.catalog_tab_addons, R.string.catalog_fab_add_product),
    /** Delivery, Fetch and Refill fees and the gallon deposit. */
    FEES(R.string.catalog_tab_fees, 0);

    @StringRes
    private final int titleRes;
    @StringRes
    private final int addRes;

    CatalogTab(@StringRes int titleRes, @StringRes int addRes) {
        this.titleRes = titleRes;
        this.addRes = addRes;
    }

    /** Returns the tab title. */
    @StringRes
    public int getTitleRes() {
        return titleRes;
    }

    /** Returns the label of the add button, or 0 when the tab has none. */
    @StringRes
    public int getAddRes() {
        return addRes;
    }

    /** Returns true when the tab has an add button. */
    public boolean hasAdd() {
        return addRes != 0;
    }
}
