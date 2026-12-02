package com.h2ok.prannsss.app.ui.owner.expenses;

import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;

import java.util.Objects;

/** Fills and reads the category chips of the expense sheet: one chip for each manual category (D3). */
public final class ExpenseCategoryChips {

    /** Receives the category the owner picked. */
    @FunctionalInterface
    public interface OnCategoryChosen {
        /**
         * Called when a chip becomes selected.
         *
         * @param category the chosen category
         */
        void onChosen(@NonNull ExpenseCategory category);
    }

    private ExpenseCategoryChips() {
    }

    /**
     * Adds a chip for every manual category to an empty group.
     *
     * @param group the chip group, required
     * @param listener told when a chip is picked, may be null
     */
    public static void populate(@NonNull ChipGroup group, @Nullable OnCategoryChosen listener) {
        Objects.requireNonNull(group, "group");
        group.removeAllViews();
        group.setSingleSelection(true);
        for (ExpenseCategory category : ExpenseCategory.values()) {
            if (!category.isManual()) {
                continue;
            }
            Chip chip = (Chip) LayoutInflater.from(group.getContext())
                    .inflate(R.layout.item_expense_category_chip, group, false);
            chip.setId(View.generateViewId());
            chip.setTag(category);
            chip.setText(ExpenseTexts.category(category));
            chip.setCheckable(true);
            chip.setOnCheckedChangeListener((button, checked) -> {
                if (checked && listener != null) {
                    listener.onChosen(category);
                }
            });
            group.addView(chip);
        }
    }

    /**
     * Reads the picked category.
     *
     * @param group the chip group, required
     * @return the category, or null when none is picked
     */
    @Nullable
    public static ExpenseCategory selected(@NonNull ChipGroup group) {
        View chip = Objects.requireNonNull(group, "group").findViewById(group.getCheckedChipId());
        return chip == null ? null : (ExpenseCategory) chip.getTag();
    }

    /**
     * Picks a category, or clears the pick.
     *
     * @param group the chip group, required
     * @param category the category to pick, null to clear
     */
    public static void select(@NonNull ChipGroup group, @Nullable ExpenseCategory category) {
        Objects.requireNonNull(group, "group");
        if (category == null) {
            group.clearCheck();
            return;
        }
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (category == child.getTag()) {
                group.check(child.getId());
                return;
            }
        }
    }
}
