package com.h2ok.prannsss.app.ui.owner.inventory;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewInventoryBannerBinding;

/** Warning banner that says how many inventory items are under their reorder level. */
public class LowStockBannerView extends MaterialCardView {

    private final ViewInventoryBannerBinding binding;

    /**
     * Creates the banner.
     *
     * @param context the view context
     */
    public LowStockBannerView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the banner from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public LowStockBannerView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs, com.google.android.material.R.attr.materialCardViewStyle);
        binding = ViewInventoryBannerBinding.inflate(LayoutInflater.from(context), this);
    }

    /**
     * Shows the count; the banner hides itself when nothing is low.
     *
     * @param count how many items are low, zero or more
     */
    public void setLowCount(int count) {
        setVisibility(count > 0 ? VISIBLE : GONE);
        binding.inventoryBannerTitle.setText(
                getResources().getQuantityString(R.plurals.inventory_banner_low, count, count));
    }
}
