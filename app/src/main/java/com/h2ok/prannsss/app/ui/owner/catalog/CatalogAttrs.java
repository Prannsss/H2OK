package com.h2ok.prannsss.app.ui.owner.catalog;

import androidx.annotation.AttrRes;

/** Material theme attributes the catalog screens read in code. */
final class CatalogAttrs {

    /** Container color of an offered price cell. */
    @AttrRes
    static final int SECONDARY_CONTAINER = com.google.android.material.R.attr.colorSecondaryContainer;
    /** Content color on {@link #SECONDARY_CONTAINER}. */
    @AttrRes
    static final int ON_SECONDARY_CONTAINER =
            com.google.android.material.R.attr.colorOnSecondaryContainer;
    /** Container color of a cell that is not offered. */
    @AttrRes
    static final int SURFACE_CONTAINER = com.google.android.material.R.attr.colorSurfaceContainer;
    /** Page background, used for the fading edge of the scrolling grid. */
    @AttrRes
    static final int SURFACE = com.google.android.material.R.attr.colorSurface;
    /** Muted content color. */
    @AttrRes
    static final int ON_SURFACE_VARIANT = com.google.android.material.R.attr.colorOnSurfaceVariant;

    private CatalogAttrs() {
    }
}
