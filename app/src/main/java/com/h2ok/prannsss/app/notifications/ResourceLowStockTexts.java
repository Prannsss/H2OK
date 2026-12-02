package com.h2ok.prannsss.app.notifications;

import android.content.Context;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.ui.owner.inventory.QuantityFormat;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link LowStockTexts} read from the string resources. */
@Singleton
public final class ResourceLowStockTexts implements LowStockTexts {

    private final Context context;

    /**
     * Creates the texts.
     *
     * @param context the application context, required
     */
    @Inject
    public ResourceLowStockTexts(@NonNull @ApplicationContext Context context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @NonNull
    @Override
    public String title(@NonNull List<InventoryItem> items) {
        requireItems(items);
        if (items.size() == 1) {
            return context.getString(R.string.alert_low_stock_title_one, items.get(0).getName());
        }
        return context.getResources().getQuantityString(R.plurals.alert_low_stock_title_many, items.size(),
                items.size());
    }

    @NonNull
    @Override
    public String body(@NonNull List<InventoryItem> items) {
        requireItems(items);
        if (items.size() == 1) {
            InventoryItem item = items.get(0);
            return context.getString(R.string.alert_low_stock_body_one, onHand(item), reorder(item));
        }
        StringBuilder lines = new StringBuilder();
        for (InventoryItem item : items) {
            if (lines.length() > 0) {
                lines.append('\n');
            }
            lines.append(context.getString(R.string.alert_low_stock_line, item.getName(), onHand(item),
                    reorder(item)));
        }
        return lines.toString();
    }

    private static String onHand(InventoryItem item) {
        return QuantityFormat.withUnit(item.getOnHand(), item.getUnit());
    }

    private static String reorder(InventoryItem item) {
        return QuantityFormat.withUnit(item.getReorderLevel(), item.getUnit());
    }

    private static void requireItems(List<InventoryItem> items) {
        if (Objects.requireNonNull(items, "items").isEmpty()) {
            throw new IllegalArgumentException("items must not be empty");
        }
    }
}
