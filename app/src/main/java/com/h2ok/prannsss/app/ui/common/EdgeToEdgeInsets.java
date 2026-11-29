package com.h2ok.prannsss.app.ui.common;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.h2ok.prannsss.app.ui.components.PillNavigationBar;

import java.util.Objects;

/** Shared system-bar and keyboard inset handling for the edge-to-edge activities. */
public final class EdgeToEdgeInsets {

    private EdgeToEdgeInsets() {
    }

    /**
     * Insets a full screen: padding follows the system bars, and the bottom follows the keyboard
     * when it is taller than the navigation bar.
     *
     * @param root the activity's root view, not null
     */
    public static void applyToScreen(@NonNull View root) {
        Objects.requireNonNull(root, "root");
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = systemBars(windowInsets);
            int keyboard = windowInsets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard));
            return WindowInsetsCompat.CONSUMED;
        });
    }

    /**
     * Insets a shell with a bottom navigation: the root keeps clear of the status bar and,
     * while the keyboard is open, the keyboard; the navigation bar handles the gesture area
     * itself (a {@link PillNavigationBar} gets the inset, other views are padded) and is hidden while the keyboard is open.
     *
     * @param root the shell's root view, not null
     * @param bottomNav the bottom navigation, or null when the shell has none
     */
    public static void applyToShell(@NonNull View root, @Nullable View bottomNav) {
        Objects.requireNonNull(root, "root");
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = systemBars(windowInsets);
            int keyboard = windowInsets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            boolean keyboardShown = keyboard > bars.bottom;
            view.setPadding(bars.left, bars.top, bars.right, keyboardShown ? keyboard : 0);
            if (bottomNav != null) {
                if (bottomNav instanceof PillNavigationBar) {
                    ((PillNavigationBar) bottomNav).setBottomSystemInset(bars.bottom);
                } else {
                    bottomNav.setPadding(0, 0, 0, bars.bottom);
                }
                bottomNav.setVisibility(keyboardShown ? View.GONE : View.VISIBLE);
            }
            return windowInsets;
        });
    }

    private static Insets systemBars(WindowInsetsCompat windowInsets) {
        return windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                | WindowInsetsCompat.Type.displayCutout());
    }
}
