package com.h2ok.prannsss.app.ui.owner.inventory;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Objects;

/** Formats stock amounts for display with grouped thousands, for example {@code 1,250.5 L}. */
public final class QuantityFormat {

    /** The true minus sign used for negative amounts. */
    private static final String MINUS = "−";
    private static final String PLUS = "+";
    private static final long MILLI_PER_UNIT = 1_000L;

    private QuantityFormat() {
    }

    /**
     * Formats an amount without a unit.
     *
     * @param quantity the amount, required
     * @return for example {@code 1,250.5}, or {@code −3} for a negative amount
     */
    @NonNull
    public static String plain(@NonNull Quantity quantity) {
        Objects.requireNonNull(quantity, "quantity");
        return (quantity.isNegative() ? MINUS : "") + magnitude(quantity);
    }

    /**
     * Formats an amount with its unit symbol.
     *
     * @param quantity the amount, required
     * @param unit the unit, required
     * @return for example {@code 97 pcs} or {@code 1,250.5 L}
     */
    @NonNull
    public static String withUnit(@NonNull Quantity quantity, @NonNull QuantityUnit unit) {
        return plain(quantity) + " " + Objects.requireNonNull(unit, "unit").getSymbol();
    }

    /**
     * Formats a stock change with an explicit sign.
     *
     * @param quantity the signed change, required
     * @return for example {@code +100} or {@code −3}
     */
    @NonNull
    public static String signed(@NonNull Quantity quantity) {
        Objects.requireNonNull(quantity, "quantity");
        return (quantity.isNegative() ? MINUS : PLUS) + magnitude(quantity);
    }

    private static String magnitude(Quantity quantity) {
        long milli = Math.abs(quantity.getMilli());
        NumberFormat grouping = NumberFormat.getIntegerInstance(Locale.US);
        String whole = grouping.format(milli / MILLI_PER_UNIT);
        String plain = quantity.toPlainString();
        int dot = plain.indexOf('.');
        return dot < 0 ? whole : whole + plain.substring(dot);
    }
}
