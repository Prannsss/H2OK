package com.h2ok.prannsss.app.ui.common.settings;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.ui.components.SwitchRowView;

import java.util.Objects;

/** Connects a {@link SwitchRowView} to the {@link VibrationViewModel}; used by the owner and buyer screens. */
public final class VibrationRow {

    private VibrationRow() {
    }

    /**
     * Shows the saved vibration choice in the row and saves each flip of the switch.
     *
     * @param row the Vibration row, required
     * @param viewModel the vibration state, required
     * @param owner the lifecycle the observer follows, required
     */
    public static void bind(@NonNull SwitchRowView row, @NonNull VibrationViewModel viewModel,
            @NonNull LifecycleOwner owner) {
        Objects.requireNonNull(row, "row");
        Objects.requireNonNull(viewModel, "viewModel");
        Objects.requireNonNull(owner, "owner");
        row.setOnSwitchChangeListener((view, checked) -> viewModel.setEnabled(checked));
        viewModel.isEnabled().observe(owner, enabled -> row.setSwitchChecked(Boolean.TRUE.equals(enabled)));
    }
}
