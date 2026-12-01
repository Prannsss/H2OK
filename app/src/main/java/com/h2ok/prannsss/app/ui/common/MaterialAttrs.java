package com.h2ok.prannsss.app.ui.common;

import androidx.annotation.AttrRes;

import com.google.android.material.R;

/**
 * Theme attributes that come from the Material library rather than from the app. They live here
 * so screens, which import the app's own {@code R}, do not need fully qualified names.
 */
public final class MaterialAttrs {

    /** Container color for error states. */
    @AttrRes
    public static final int ERROR_CONTAINER = R.attr.colorErrorContainer;
    /** Content color on {@link #ERROR_CONTAINER}. */
    @AttrRes
    public static final int ON_ERROR_CONTAINER = R.attr.colorOnErrorContainer;
    /** Highest surface container color. */
    @AttrRes
    public static final int SURFACE_CONTAINER_HIGHEST = R.attr.colorSurfaceContainerHighest;
    /** Content color on a surface. */
    @AttrRes
    public static final int ON_SURFACE = R.attr.colorOnSurface;

    /** Main brand color. */
    @AttrRes
    public static final int PRIMARY = androidx.appcompat.R.attr.colorPrimary;
    /** Secondary text and icon color on a surface. */
    @AttrRes
    public static final int ON_SURFACE_VARIANT = R.attr.colorOnSurfaceVariant;
    /** Subtle outline and divider color. */
    @AttrRes
    public static final int OUTLINE_VARIANT = R.attr.colorOutlineVariant;

    private MaterialAttrs() {
    }
}
