package com.h2ok.prannsss.app.ui.owner.catalog;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.GridLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ItemCatalogPriceCellBinding;
import com.h2ok.prannsss.app.databinding.ItemCatalogPriceHeaderBinding;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;

import java.util.Objects;

/**
 * The price grid: container sizes down the side, water types across the top, and the refill
 * price (or "Not offered") in each cell. It scrolls sideways when the columns do not fit, and
 * every cell grows with the font size.
 */
public class PriceGridView extends HorizontalScrollView {

    /** Receives a tap on a price cell. */
    @FunctionalInterface
    public interface OnCellClickListener {
        /**
         * Called when a cell was tapped.
         *
         * @param sizeId the size of the row
         * @param typeId the water type of the column
         */
        void onCellClick(@NonNull String sizeId, @NonNull String typeId);
    }

    private final GridLayout table;
    private final LayoutInflater inflater;
    @Nullable
    private OnCellClickListener listener;

    /**
     * Creates an empty grid.
     *
     * @param context the view context
     */
    public PriceGridView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates an empty grid from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public PriceGridView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        inflater = LayoutInflater.from(context);
        setHorizontalScrollBarEnabled(false);
        setClipToPadding(false);
        table = new GridLayout(context);
        addView(table, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
    }

    /**
     * Sets the cell tap listener.
     *
     * @param listener the listener, or null for none
     */
    public void setOnCellClickListener(@Nullable OnCellClickListener listener) {
        this.listener = listener;
    }

    /**
     * Shows the prices of a catalog. All sizes and water types are shown, hidden ones dimmed.
     *
     * @param catalog the catalog
     */
    public void setCatalog(@NonNull Catalog catalog) {
        Objects.requireNonNull(catalog, "catalog");
        table.removeAllViews();
        if (catalog.allSizes().isEmpty() || catalog.allWaterTypes().isEmpty()) {
            return;
        }
        table.setColumnCount(catalog.allWaterTypes().size() + 1);
        addCell(headerCell(getContext().getString(R.string.catalog_prices_corner), false), 0, 0);
        int column = 1;
        for (WaterType type : catalog.allWaterTypes()) {
            addCell(headerCell(type.getName(), !type.isActive()), 0, column++);
        }
        int row = 1;
        for (ContainerSize size : catalog.allSizes()) {
            addCell(headerCell(size.getShortName(), !size.isActive()), row, 0);
            column = 1;
            for (WaterType type : catalog.allWaterTypes()) {
                addCell(priceCell(catalog, size, type), row, column++);
            }
            row++;
        }
    }

    private void addCell(View cell, int row, int column) {
        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(row), GridLayout.spec(column, GridLayout.FILL));
        params.setGravity(android.view.Gravity.FILL_HORIZONTAL | android.view.Gravity.CENTER_VERTICAL);
        table.addView(cell, params);
    }

    private View headerCell(String text, boolean hidden) {
        ItemCatalogPriceHeaderBinding cell = ItemCatalogPriceHeaderBinding.inflate(inflater, table, false);
        cell.catalogPriceHeaderText.setText(text);
        cell.catalogPriceHeaderHidden.setVisibility(hidden ? VISIBLE : GONE);
        cell.getRoot().setAlpha(hidden ? DIMMED_ALPHA : 1f);
        return cell.getRoot();
    }

    private View priceCell(Catalog catalog, ContainerSize size, WaterType type) {
        ItemCatalogPriceCellBinding cell = ItemCatalogPriceCellBinding.inflate(inflater, table, false);
        RefillPrice price = PriceLookup.find(catalog, size.getId(), type.getId()).orElse(null);
        boolean offered = price != null && price.isActive();
        String text = offered
                ? PesoFormatter.format(price.getPriceCentavos())
                : getContext().getString(R.string.catalog_price_not_offered);
        cell.catalogPriceCellText.setText(text);
        MaterialCardView card = cell.getRoot();
        card.setCardBackgroundColor(MaterialColors.getColor(card, offered
                ? CatalogAttrs.SECONDARY_CONTAINER : CatalogAttrs.SURFACE_CONTAINER));
        cell.catalogPriceCellText.setTextColor(MaterialColors.getColor(card, offered
                ? CatalogAttrs.ON_SECONDARY_CONTAINER : CatalogAttrs.ON_SURFACE_VARIANT));
        card.setAlpha(size.isActive() && type.isActive() ? 1f : DIMMED_ALPHA);
        card.setContentDescription(getContext().getString(R.string.catalog_price_cell_description,
                size.getShortName(), type.getName(), text));
        card.setOnClickListener(v -> {
            if (listener != null) {
                listener.onCellClick(size.getId(), type.getId());
            }
        });
        return card;
    }

    private static final float DIMMED_ALPHA = 0.6f;
}
