package com.h2ok.prannsss.app.ui.buyer.schedules;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.util.Objects;

/** One way to pay shown in the schedule editor, and whether it is the chosen one. Immutable. */
public final class SchedulePayOption {

    private final PaymentMethod method;
    private final boolean selected;

    /**
     * Creates an option.
     *
     * @param method the payment method
     * @param selected true for the chosen one
     */
    public SchedulePayOption(@NonNull PaymentMethod method, boolean selected) {
        this.method = Objects.requireNonNull(method, "method");
        this.selected = selected;
    }

    /** Returns the payment method. */
    @NonNull
    public PaymentMethod getMethod() {
        return method;
    }

    /** Returns true for the chosen option. */
    public boolean isSelected() {
        return selected;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SchedulePayOption)) {
            return false;
        }
        SchedulePayOption other = (SchedulePayOption) o;
        return selected == other.selected && method == other.method;
    }

    @Override
    public int hashCode() {
        return Objects.hash(method, selected);
    }

    @NonNull
    @Override
    public String toString() {
        return "SchedulePayOption{" + method + (selected ? " selected" : "") + '}';
    }
}
