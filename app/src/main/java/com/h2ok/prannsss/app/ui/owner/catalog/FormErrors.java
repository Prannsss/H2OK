package com.h2ok.prannsss.app.ui.owner.catalog;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/** Immutable validation result of a catalog edit form: one optional error per field. */
public final class FormErrors {

    /** A form with no errors. */
    public static final FormErrors NONE = new FormErrors(null, null, null);

    private final FieldError name;
    private final FieldError shortName;
    private final FieldError amount;

    /**
     * Creates a result.
     *
     * @param name the error of the name field, or null
     * @param shortName the error of the short name field, or null
     * @param amount the error of the liters or price field, or null
     */
    public FormErrors(@Nullable FieldError name, @Nullable FieldError shortName,
            @Nullable FieldError amount) {
        this.name = name;
        this.shortName = shortName;
        this.amount = amount;
    }

    /** Returns the name error, or null. */
    @Nullable
    public FieldError getName() {
        return name;
    }

    /** Returns the short name error, or null. */
    @Nullable
    public FieldError getShortName() {
        return shortName;
    }

    /** Returns the liters or price error, or null. */
    @Nullable
    public FieldError getAmount() {
        return amount;
    }

    /** Returns true when no field has an error. */
    public boolean isValid() {
        return name == null && shortName == null && amount == null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FormErrors)) {
            return false;
        }
        FormErrors other = (FormErrors) o;
        return name == other.name && shortName == other.shortName && amount == other.amount;
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, shortName, amount);
    }

    @NonNull
    @Override
    public String toString() {
        return "FormErrors{name=" + name + ", shortName=" + shortName + ", amount=" + amount + '}';
    }
}
