package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ViewDashboardTileBinding;
import com.h2ok.prannsss.app.ui.motion.CountUpAnimator;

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
        describe(label, value.toString());
    }

    /**
     * Sets the label and a whole-number value that counts up when it changes while the tile is
     * shown. The tile is described with the final value.
     *
     * @param label the small text on top, required
     * @param count the number to show
     * @param animate true to count from the value shown now, false to set it at once
     */
    public void setCount(@NonNull CharSequence label, long count, boolean animate) {
        Objects.requireNonNull(label, "label");
        binding.dashboardTileLabel.setText(label);
        CountUpAnimator.animateCount(binding.dashboardTileValue, count, animate);
        describe(label, Long.toString(count));
    }

    /**
     * Sets the label and an amount that counts up when it changes while the tile is shown. The
     * tile is described with the final amount.
     *
     * @param label the small text on top, required
     * @param centavos the amount in centavos
     * @param animate true to count from the value shown now, false to set it at once
     */
    public void setMoney(@NonNull CharSequence label, long centavos, boolean animate) {
        Objects.requireNonNull(label, "label");
        binding.dashboardTileLabel.setText(label);
        CountUpAnimator.animateMoney(binding.dashboardTileValue, centavos, animate);
        describe(label, PesoFormatter.format(centavos));
    }

    private void describe(CharSequence label, String value) {
        setContentDescription(getContext().getString(R.string.dashboard_tile_description, label, value));
    }
}
