package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.ExpenseRepository;
import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.report.ReportRange;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory {@link ExpenseRepository}. A saved expense with id {@link #NEW_ID} gets {@code expense1},
 * {@code expense2}, ...; an update keeps {@code createdAt} and sets {@code updatedAt} from the clock.
 * Each observed range is kept live.
 */
public class FakeExpenseRepository implements ExpenseRepository {

    private final Clock clock;
    private final Map<String, Expense> expenses = new LinkedHashMap<>();
    private final List<Observed> observed = new ArrayList<>();
    private AppError failure;
    private int idCounter;

    /** Creates an empty fake that uses the system clock. */
    public FakeExpenseRepository() {
        this(Clock.systemDefaultZone());
    }

    /**
     * Creates an empty fake.
     *
     * @param clock supplies the saved times
     */
    public FakeExpenseRepository(@NonNull Clock clock) {
        this.clock = clock;
    }

    /** Makes every write fail with the error; null clears. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    /** Puts an expense directly (keeping its id and times), for test setup. */
    public void putExpense(@NonNull Expense expense) {
        expenses.put(expense.getId(), expense);
        publish();
    }

    /** Returns the stored expense, or null. */
    @Nullable
    public Expense getExpense(@NonNull String id) {
        return expenses.get(id);
    }

    /** Returns every stored expense, in the order they were saved. */
    @NonNull
    public List<Expense> getAll() {
        return List.copyOf(expenses.values());
    }

    @NonNull
    @Override
    public LiveData<Result<List<Expense>>> observeExpenses(@NonNull ReportRange range) {
        Observed o = new Observed(range);
        observed.add(o);
        publish();
        return o.live;
    }

    @Override
    public void save(@NonNull Expense expense, @NonNull Callback<Expense> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        Expense saved;
        if (NEW_ID.equals(expense.getId())) {
            saved = expense.toBuilder().id("expense" + (++idCounter)).createdAt(clock.instant())
                    .updatedAt(clock.instant()).build();
        } else {
            Expense stored = expenses.get(expense.getId());
            if (stored == null) {
                callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND,
                        "No expense " + expense.getId())));
                return;
            }
            saved = expense.toBuilder().createdAt(stored.getCreatedAt()).updatedAt(clock.instant()).build();
        }
        expenses.put(saved.getId(), saved);
        publish();
        callback.onResult(Result.success(saved));
    }

    @Override
    public void delete(@NonNull String id, @NonNull Callback<Void> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        if (expenses.remove(id) == null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No expense " + id)));
            return;
        }
        publish();
        callback.onResult(Result.success(null));
    }

    private void publish() {
        for (Observed o : observed) {
            List<Expense> list = new ArrayList<>();
            for (Expense e : expenses.values()) {
                if (o.range.containsDate(e.getDate())) {
                    list.add(e);
                }
            }
            list.sort(Comparator.comparing(Expense::getDate).reversed()
                    .thenComparing(Comparator.comparing(Expense::getCreatedAt).reversed())
                    .thenComparing(Expense::getId));
            o.live.setValue(Result.success(List.copyOf(list)));
        }
    }

    /** A live list of expenses for a range. */
    private static final class Observed {
        private final ReportRange range;
        private final MutableLiveData<Result<List<Expense>>> live = new MutableLiveData<>();

        Observed(ReportRange range) {
            this.range = range;
        }
    }
}
