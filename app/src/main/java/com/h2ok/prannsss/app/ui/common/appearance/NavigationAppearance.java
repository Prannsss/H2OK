package com.h2ok.prannsss.app.ui.common.appearance;

import androidx.annotation.NonNull;

import java.util.Objects;

/** Immutable look of the bottom navigation: its style and whether item names are shown. */
public final class NavigationAppearance {

    /** Compact bar with item names, the look before the owner changes anything. */
    public static final NavigationAppearance DEFAULT =
            new NavigationAppearance(NavigationStyle.COMPACT, true);

    private final NavigationStyle style;
    private final boolean showLabels;

    /**
     * Creates an appearance.
     *
     * @param style the bar style, not null
     * @param showLabels true to show the item names under the icons
     */
    public NavigationAppearance(@NonNull NavigationStyle style, boolean showLabels) {
        this.style = Objects.requireNonNull(style, "style");
        this.showLabels = showLabels;
    }

    /** The bar style. */
    @NonNull
    public NavigationStyle getStyle() {
        return style;
    }

    /** True when item names are shown under the icons. */
    public boolean isShowLabels() {
        return showLabels;
    }

    /** Returns a copy with another style. */
    @NonNull
    public NavigationAppearance withStyle(@NonNull NavigationStyle newStyle) {
        return new NavigationAppearance(newStyle, showLabels);
    }

    /** Returns a copy with item names shown or hidden. */
    @NonNull
    public NavigationAppearance withShowLabels(boolean show) {
        return new NavigationAppearance(style, show);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof NavigationAppearance)) {
            return false;
        }
        NavigationAppearance that = (NavigationAppearance) other;
        return showLabels == that.showLabels && style == that.style;
    }

    @Override
    public int hashCode() {
        return Objects.hash(style, showLabels);
    }

    @NonNull
    @Override
    public String toString() {
        return "NavigationAppearance{style=" + style + ", showLabels=" + showLabels + '}';
    }
}
