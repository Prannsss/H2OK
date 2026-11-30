package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ViewProductTileBinding;

/**
 * A tappable product tile: name, optional second line, price, and a badge with a check and the
 * count once the product is in the cart. A tap adds one; a long press asks for more actions.
 */
public class ProductTileView extends MaterialCardView {

    /** Receives taps on the tile. */
    @FunctionalInterface
    public interface OnTileTapListener {
        /**
         * Called when the tile was tapped.
         *
         * @param view the tile
         */
        void onTileTap(@NonNull ProductTileView view);
    }

    /** Receives long presses on the tile. */
    @FunctionalInterface
    public interface OnTileLongPressListener {
        /**
         * Called when the tile was pressed and held.
         *
         * @param view the tile
         */
        void onTileLongPress(@NonNull ProductTileView view);
    }

    private final ViewProductTileBinding binding;
    private String title = "";
    @Nullable
    private String subtitle;
    private long priceCentavos;
    private int count;

    /**
     * Creates a tile.
     *
     * @param context the view context
     */
    public ProductTileView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates a tile from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public ProductTileView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.materialCardViewFilledStyle);
    }

    /**
     * Creates a tile from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public ProductTileView(@NonNull Context context, @Nullable AttributeSet attrs,
            @AttrRes int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        binding = ViewProductTileBinding.inflate(LayoutInflater.from(context), this);
        setClickable(true);
        setFocusable(true);
        setCheckable(false);
        BounceTouchHelper.attach(this);
        render();
    }

    /**
     * Sets what the tile shows.
     *
     * @param newTitle the main name
     * @param newSubtitle the second line, or null
     * @param newPriceCentavos the price of one in centavos
     */
    public void setProduct(@NonNull String newTitle, @Nullable String newSubtitle,
            long newPriceCentavos) {
        this.title = newTitle;
        this.subtitle = newSubtitle;
        this.priceCentavos = newPriceCentavos;
        render();
    }

    /**
     * Sets how many of the product are in the cart; the badge and the highlight show from 1.
     *
     * @param newCount zero or more
     */
    public void setCount(int newCount) {
        this.count = Math.max(0, newCount);
        render();
    }

    /** Returns how many of the product are in the cart. */
    public int getCount() {
        return count;
    }

    /**
     * Sets the tap listener.
     *
     * @param listener the listener, or null to remove it
     */
    public void setOnTileTapListener(@Nullable OnTileTapListener listener) {
        setOnClickListener(listener == null ? null : v -> listener.onTileTap(this));
    }

    /**
     * Sets the long-press listener.
     *
     * @param listener the listener, or null to remove it
     */
    public void setOnTileLongPressListener(@Nullable OnTileLongPressListener listener) {
        setOnLongClickListener(listener == null ? null : v -> {
            listener.onTileLongPress(this);
            return true;
        });
    }

    private void render() {
        binding.tileTitle.setText(title);
        binding.tileSubtitle.setText(subtitle);
        binding.tileSubtitle.setVisibility(subtitle == null ? View.GONE : View.VISIBLE);
        binding.tilePrice.setText(PesoFormatter.format(priceCentavos));
        boolean selected = count > 0;
        binding.tileBadge.setVisibility(selected ? View.VISIBLE : View.GONE);
        binding.tileCount.setText(String.valueOf(count));
        setCardBackgroundColor(MaterialColors.getColor(this, selected
                ? com.google.android.material.R.attr.colorPrimaryContainer
                : com.google.android.material.R.attr.colorSurfaceContainer));
        setStrokeColor(MaterialColors.getColor(this,
                androidx.appcompat.R.attr.colorPrimary));
        setStrokeWidth(selected ? getResources().getDimensionPixelSize(R.dimen.tile_selected_stroke) : 0);
        String price = PesoFormatter.format(priceCentavos);
        String name = subtitle == null ? title : title + ", " + subtitle;
        setContentDescription(selected
                ? getResources().getString(R.string.counter_tile_description_in_cart, name, price, count)
                : getResources().getString(R.string.counter_tile_description, name, price));
    }
}
