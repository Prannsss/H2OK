package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewDashboardTileBinding;

import java.util.Objects;

/** A tappable Dashboard tile: a small label over a big value, such as "New" over "3". */
public class DashboardTileView extends MaterialCardView {

    private final ViewDashboardTileBinding binding;

    /**
     * Creates the tile in code.
     *
     * @param context the view context
     */
    public DashboardTileView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the tile from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public DashboardTileView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs, com.google.android.material.R.attr.materialCardViewStyle);
        binding = ViewDashboardTileBinding.inflate(LayoutInflater.from(context), this);
        setClickable(true);
        setFocusable(true);
    }

    /**
     * Sets the label and the value, and describes the tile for screen readers.
     *
     * @param label the small text on top, required
     * @param value the big text, required
     */
    public void setContent(@NonNull CharSequence label, @NonNull CharSequence value) {
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(value, "value");
        binding.dashboardTileLabel.setText(label);
        binding.dashboardTileValue.setText(value);
        setContentDescription(getContext().getString(R.string.dashboard_tile_description, label, value));
    }
}
