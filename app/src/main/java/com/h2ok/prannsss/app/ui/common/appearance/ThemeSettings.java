package com.h2ok.prannsss.app.ui.common.appearance;

import androidx.annotation.NonNull;

import java.util.Objects;

/** The saved theme choices: light or dark, and whether the phone's wallpaper colors are used. Immutable. */
public final class ThemeSettings {

    /** Follow the phone, the app's own colors. */
    public static final ThemeSettings DEFAULT = new ThemeSettings(ThemeMode.SYSTEM, false);

    private final ThemeMode mode;
    private final boolean dynamicColor;

    /**
     * Creates the settings.
     *
     * @param mode the light/dark choice, required
     * @param dynamicColor whether wallpaper colors are used where the phone supports them
     */
    public ThemeSettings(@NonNull ThemeMode mode, boolean dynamicColor) {
        this.mode = Objects.requireNonNull(mode, "mode");
        this.dynamicColor = dynamicColor;
    }

    /** The light/dark choice. */
    @NonNull
    public ThemeMode getMode() {
        return mode;
    }

    /** Whether the user switched Dynamic color on. */
    public boolean isDynamicColor() {
        return dynamicColor;
    }

    /** Returns a copy with another mode. */
    @NonNull
    public ThemeSettings withMode(@NonNull ThemeMode newMode) {
        return new ThemeSettings(newMode, dynamicColor);
    }

    /** Returns a copy with Dynamic color on or off. */
    @NonNull
    public ThemeSettings withDynamicColor(boolean enabled) {
        return new ThemeSettings(mode, enabled);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ThemeSettings)) {
            return false;
        }
        ThemeSettings other = (ThemeSettings) o;
        return mode == other.mode && dynamicColor == other.dynamicColor;
    }

    @Override
    public int hashCode() {
        return Objects.hash(mode, dynamicColor);
    }

    @NonNull
    @Override
    public String toString() {
        return "ThemeSettings{" + mode + ", dynamicColor=" + dynamicColor + '}';
    }
}
