package com.h2ok.prannsss.app.ui.owner.inventory;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;

import java.util.Objects;

/** Parses amounts typed into inventory forms. */
final class InventoryInput {

    private static final long MILLI_PER_UNIT = 1_000L;

    private InventoryInput() {
    }

    /**
     * Parses a typed amount for a unit: whole numbers for pieces, up to three decimals for liters.
     *
     * @param text the typed text, required
     * @param unit the item's unit, required
     * @return the amount, or null when the text is not a valid amount for the unit
     */
    @Nullable
    static Quantity parseAmount(@NonNull String text, @NonNull QuantityUnit unit) {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(unit, "unit");
        String trimmed = text.trim().replace(",", "");
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            Quantity quantity = Quantity.parse(trimmed);
            if (unit == QuantityUnit.PIECES && quantity.getMilli() % MILLI_PER_UNIT != 0L) {
                return null;
            }
            return quantity;
        } catch (IllegalArgumentException | ArithmeticException e) {
            return null;
        }
    }
}
