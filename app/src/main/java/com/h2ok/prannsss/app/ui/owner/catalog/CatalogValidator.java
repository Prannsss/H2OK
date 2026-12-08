package com.h2ok.prannsss.app.ui.owner.catalog;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.core.Money;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.text.TextNormalizer;

import java.util.Objects;
import java.util.regex.Pattern;

/** Pure validation and parsing of the texts typed into the catalog forms. */
public final class CatalogValidator {

    /** Longest accepted name or short name. */
    public static final int MAX_NAME_LENGTH = 40;

    private static final Pattern TOO_MANY_DECIMALS = Pattern.compile("-?[0-9]+\\.[0-9]{4,}");

    private CatalogValidator() {
    }

    /**
     * Checks a name.
     *
     * @param raw the typed text
     * @return the problem, or null when the name is fine
     */
    @Nullable
    public static FieldError nameError(@NonNull String raw) {
        String text = TextNormalizer.singleLine(Objects.requireNonNull(raw, "raw"));
        if (text.isEmpty()) {
            return FieldError.EMPTY;
        }
        return text.length() > MAX_NAME_LENGTH ? FieldError.TOO_LONG : null;
    }

    /**
     * Checks a container capacity in liters: a positive number with at most three decimals.
     *
     * @param raw the typed text
     * @return the problem, or null when the text is fine
     */
    @Nullable
    public static FieldError litersError(@NonNull String raw) {
        String text = Objects.requireNonNull(raw, "raw").trim();
        if (text.isEmpty()) {
            return FieldError.EMPTY;
        }
        if (TOO_MANY_DECIMALS.matcher(text).matches()) {
            return FieldError.TOO_MANY_DECIMALS;
        }
        try {
            return Quantity.parse(text).isPositive() ? null : FieldError.NOT_POSITIVE;
        } catch (IllegalArgumentException | ArithmeticException e) {
            return FieldError.INVALID_NUMBER;
        }
    }

    /**
     * Reads a capacity in liters that passed {@link #litersError}.
     *
     * @param raw the typed text
     * @return the capacity
     * @throws IllegalArgumentException if the text is not a valid quantity
     */
    @NonNull
    public static Quantity parseLiters(@NonNull String raw) {
        return Quantity.parse(Objects.requireNonNull(raw, "raw").trim());
    }

    /**
     * Checks a price in pesos: digits with an optional one or two decimals. Never negative.
     *
     * @param raw the typed text
     * @return the problem, or null when the text is fine
     */
    @Nullable
    public static FieldError priceError(@NonNull String raw) {
        String text = Objects.requireNonNull(raw, "raw").trim();
        if (text.isEmpty()) {
            return FieldError.EMPTY;
        }
        try {
            Money.parse(text);
            return null;
        } catch (IllegalArgumentException e) {
            return FieldError.INVALID_NUMBER;
        }
    }

    /**
     * Reads a price that passed {@link #priceError}.
     *
     * @param raw the typed text
     * @return the price in centavos
     * @throws IllegalArgumentException if the text is not a valid price
     */
    public static long parsePriceCentavos(@NonNull String raw) {
        return Money.parse(Objects.requireNonNull(raw, "raw"));
    }

    /**
     * Checks the amount of a recipe line: blank means zero, otherwise a number from zero with at
     * most three decimals.
     *
     * @param raw the typed text
     * @return the problem, or null when the text is fine
     */
    @Nullable
    public static FieldError recipeQuantityError(@NonNull String raw) {
        String text = Objects.requireNonNull(raw, "raw").trim();
        if (text.isEmpty()) {
            return null;
        }
        if (TOO_MANY_DECIMALS.matcher(text).matches()) {
            return FieldError.TOO_MANY_DECIMALS;
        }
        try {
            return Quantity.parse(text).isNegative() ? FieldError.INVALID_NUMBER : null;
        } catch (IllegalArgumentException | ArithmeticException e) {
            return FieldError.INVALID_NUMBER;
        }
    }

    /**
     * Reads a recipe quantity that passed {@link #recipeQuantityError}.
     *
     * @param raw the typed text, blank means zero
     * @return the quantity
     */
    @NonNull
    public static Quantity parseRecipeQuantity(@NonNull String raw) {
        String text = Objects.requireNonNull(raw, "raw").trim();
        return text.isEmpty() ? Quantity.ZERO : Quantity.parse(text);
    }

    /**
     * Checks the container size form.
     *
     * @param name the typed name
     * @param shortName the typed short name
     * @param liters the typed capacity
     * @return the errors, valid when none
     */
    @NonNull
    public static FormErrors sizeErrors(@NonNull String name, @NonNull String shortName,
            @NonNull String liters) {
        return new FormErrors(nameError(name), nameError(shortName), litersError(liters));
    }

    /**
     * Checks the water type form.
     *
     * @param name the typed name
     * @return the errors, valid when none
     */
    @NonNull
    public static FormErrors waterTypeErrors(@NonNull String name) {
        return new FormErrors(nameError(name), null, null);
    }

    /**
     * Checks the add-on form.
     *
     * @param name the typed name
     * @param price the typed price
     * @return the errors, valid when none
     */
    @NonNull
    public static FormErrors addonErrors(@NonNull String name, @NonNull String price) {
        return new FormErrors(nameError(name), null, priceError(price));
    }

    /**
     * Checks the price cell form. The price only matters while the pair is offered.
     *
     * @param price the typed price
     * @param offered whether the pair is offered
     * @return the errors, valid when none
     */
    @NonNull
    public static FormErrors priceCellErrors(@NonNull String price, boolean offered) {
        return new FormErrors(null, null, offered ? priceError(price) : null);
    }
}
