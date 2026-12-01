package com.h2ok.prannsss.app.ui.buyer.order;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ItemOrderItemRowBinding;
import com.h2ok.prannsss.app.databinding.ViewOrderWhatBinding;
import com.h2ok.prannsss.app.domain.Cart;
import com.h2ok.prannsss.app.ui.components.ChoiceGroupView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Step 1 of a new order: a stepper per container size, the water type and the add-ons. */
public class WhatStepView extends LinearLayout {

    /** Hears what the buyer changed in step 1. */
    public interface Listener {
        /**
         * A container size stepper changed.
         *
         * @param sizeId the size id
         * @param quantity the new quantity
         */
        void onSizeQuantityChanged(@NonNull String sizeId, int quantity);

        /**
         * A water type was picked.
         *
         * @param typeId the water type id
         */
        void onWaterTypeSelected(@NonNull String typeId);

        /**
         * An add-on stepper changed.
         *
         * @param addonId the add-on id
         * @param quantity the new quantity
         */
        void onAddonQuantityChanged(@NonNull String addonId, int quantity);
    }

    private final ViewOrderWhatBinding binding;
    private final Map<String, ItemOrderItemRowBinding> sizeRows = new LinkedHashMap<>();
    private final Map<String, ItemOrderItemRowBinding> addonRows = new LinkedHashMap<>();
    @Nullable
    private Listener listener;
    private boolean rendering;

    /**
     * Creates the step.
     *
     * @param context the view context
     */
    public WhatStepView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the step from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public WhatStepView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        binding = ViewOrderWhatBinding.inflate(LayoutInflater.from(context), this);
        binding.whatWaterGroup.setOnChoiceSelectedListener(id -> {
            if (!rendering && listener != null) {
                listener.onWaterTypeSelected(id);
            }
        });
    }

    /**
     * Sets the listener.
     *
     * @param listener the listener, or null to remove it
     */
    public void setListener(@Nullable Listener listener) {
        this.listener = listener;
    }

    /**
     * Draws step 1 for a state.
     *
     * @param state the screen state
     */
    public void render(@NonNull NewOrderState state) {
        Objects.requireNonNull(state, "state");
        render(state.getSizes(), state.getWaterTypes(), state.getAddons(), state.getIssue(),
                state.getDraft().isEmpty());
    }

    /**
     * Draws step 1 from its parts, for screens that build an order without a {@link NewOrderState}
     * (the schedule editor).
     *
     * @param sizes the container size rows
     * @param waterTypes the water type choices
     * @param addons the add-on rows
     * @param issue why the items cannot be used, or null
     * @param empty true when nothing is chosen yet
     */
    public void render(@NonNull List<OrderSizeRow> sizes, @NonNull List<OrderTypeOption> waterTypes,
            @NonNull List<OrderAddonRow> addons, @Nullable DraftIssue issue, boolean empty) {
        Objects.requireNonNull(sizes, "sizes");
        Objects.requireNonNull(waterTypes, "waterTypes");
        Objects.requireNonNull(addons, "addons");
        rendering = true;
        try {
            renderSizes(sizes);
            renderWater(waterTypes);
            renderAddons(addons);
            renderMessage(issue, empty);
        } finally {
            rendering = false;
        }
    }

    private void renderSizes(List<OrderSizeRow> rows) {
        List<String> ids = new ArrayList<>();
        for (OrderSizeRow row : rows) {
            ids.add(row.getId());
        }
        if (!ids.equals(new ArrayList<>(sizeRows.keySet()))) {
            sizeRows.clear();
            binding.whatSizeList.removeAllViews();
            for (OrderSizeRow row : rows) {
                ItemOrderItemRowBinding item = inflateRow(binding.whatSizeList);
                String id = row.getId();
                item.itemRowStepper.setOnValueChangeListener((view, value) -> {
                    if (!rendering && listener != null) {
                        listener.onSizeQuantityChanged(id, value);
                    }
                });
                sizeRows.put(id, item);
            }
        }
        for (OrderSizeRow row : rows) {
            ItemOrderItemRowBinding item = sizeRows.get(row.getId());
            item.itemRowName.setText(row.getName());
            item.itemRowDetail.setText(sizeDetail(row));
            item.itemRowDetail.setTextColor(MaterialColors.getColor(item.getRoot(),
                    com.google.android.material.R.attr.colorOnSurfaceVariant));
            item.itemRowStepper.setEnabled(row.isEnabled() || row.getQuantity() > 0);
            item.itemRowStepper.setValue(row.getQuantity());
            item.getRoot().setAlpha(row.isEnabled() ? 1f : 0.6f);
            item.getRoot().setContentDescription(row.getName() + ", " + sizeDetail(row));
        }
        binding.whatSizesTitle.setVisibility(rows.isEmpty() ? GONE : VISIBLE);
    }

    private String sizeDetail(OrderSizeRow row) {
        Context context = getContext();
        if (!row.isEnabled()) {
            return context.getString(R.string.order_size_not_offered, row.getNotOfferedTypeName());
        }
        Long price = row.getPriceCentavos();
        if (price == null) {
            return "";
        }
        return context.getString(row.isPriceFrom() ? R.string.order_size_price_from
                : R.string.order_size_price_each, PesoFormatter.format(price));
    }

    private void renderWater(List<OrderTypeOption> waterTypes) {
        List<ChoiceGroupView.Choice> choices = new ArrayList<>();
        boolean anyDisabled = false;
        for (OrderTypeOption type : waterTypes) {
            choices.add(new ChoiceGroupView.Choice(type.getId(), type.getName(), type.isEnabled(),
                    type.isSelected()));
            anyDisabled |= !type.isEnabled();
        }
        int visibility = choices.isEmpty() ? GONE : VISIBLE;
        binding.whatWaterTitle.setVisibility(visibility);
        binding.whatWaterGroup.setVisibility(visibility);
        binding.whatWaterHint.setVisibility(anyDisabled ? VISIBLE : GONE);
        binding.whatWaterGroup.setChoices(choices);
    }

    private void renderAddons(List<OrderAddonRow> rows) {
        List<String> ids = new ArrayList<>();
        for (OrderAddonRow row : rows) {
            ids.add(row.getId());
        }
        if (!ids.equals(new ArrayList<>(addonRows.keySet()))) {
            addonRows.clear();
            binding.whatAddonList.removeAllViews();
            for (OrderAddonRow row : rows) {
                ItemOrderItemRowBinding item = inflateRow(binding.whatAddonList);
                String id = row.getId();
                item.itemRowStepper.setOnValueChangeListener((view, value) -> {
                    if (!rendering && listener != null) {
                        listener.onAddonQuantityChanged(id, value);
                    }
                });
                addonRows.put(id, item);
            }
        }
        for (OrderAddonRow row : rows) {
            ItemOrderItemRowBinding item = addonRows.get(row.getId());
            item.itemRowName.setText(row.getName());
            String detail = getContext().getString(R.string.order_addon_price_each,
                    PesoFormatter.format(row.getPriceCentavos()));
            item.itemRowDetail.setText(detail);
            item.itemRowStepper.setValue(row.getQuantity());
            item.getRoot().setContentDescription(row.getName() + ", " + detail);
        }
        int visibility = rows.isEmpty() ? GONE : VISIBLE;
        binding.whatAddonsTitle.setVisibility(visibility);
        binding.whatAddonList.setVisibility(visibility);
    }

    private ItemOrderItemRowBinding inflateRow(LinearLayout parent) {
        ItemOrderItemRowBinding item = ItemOrderItemRowBinding.inflate(LayoutInflater.from(getContext()),
                parent, false);
        parent.addView(item.getRoot());
        return item;
    }

    private void renderMessage(@Nullable DraftIssue issue, boolean empty) {
        Context context = getContext();
        int color = com.google.android.material.R.attr.colorOnSurfaceVariant;
        String text = null;
        if (issue != null) {
            color = androidx.appcompat.R.attr.colorError;
            switch (issue) {
                case TOO_MANY_LINES:
                    text = context.getString(R.string.order_issue_too_many, Cart.MAX_LINES);
                    break;
                case MISSING_WATER_TYPE:
                    text = context.getString(R.string.order_issue_missing_type);
                    break;
                default:
                    text = context.getString(R.string.order_issue_not_offered);
                    break;
            }
        } else if (empty) {
            text = context.getString(R.string.order_what_empty);
        }
        binding.whatMessage.setText(text);
        binding.whatMessage.setTextColor(MaterialColors.getColor(binding.whatMessage, color));
        binding.whatMessage.setVisibility(text == null ? View.GONE : View.VISIBLE);
    }
}
