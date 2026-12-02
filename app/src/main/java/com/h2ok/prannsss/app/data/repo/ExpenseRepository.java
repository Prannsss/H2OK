package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.report.ReportRange;

import java.util.List;

/**
 * The expenses the owner entered (owner only). Stock-in costs are not stored here; reports add them
 * from stock movements ({@code ExpenseSummary}).
 */
public interface ExpenseRepository {

    /** Id of an expense that has not been saved yet; same value as {@link Expense#NEW_ID}. */
    String NEW_ID = Expense.NEW_ID;

    /**
     * Observes the expenses whose date is inside a range.
     *
     * @param range the period, required
     * @return live expenses, newest date first, then newest saved first
     */
    @NonNull
    LiveData<Result<List<Expense>>> observeExpenses(@NonNull ReportRange range);

    /**
     * Saves an expense: creates it with a generated id when its id is {@link #NEW_ID}, otherwise
     * updates the stored one. The repository sets {@code createdAt} and {@code updatedAt} as needed.
     *
     * @param expense the expense, required
     * @param callback receives the saved expense (final id) or an error ({@code NOT_FOUND} when
     *        updating one that no longer exists)
     */
    void save(@NonNull Expense expense, @NonNull Callback<Expense> callback);

    /**
     * Deletes an expense.
     *
     * @param id the expense id, required
     * @param callback receives success or an error ({@code NOT_FOUND} when it does not exist)
     */
    void delete(@NonNull String id, @NonNull Callback<Void> callback);
}
