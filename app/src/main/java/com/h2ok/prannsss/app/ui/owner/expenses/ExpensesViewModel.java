package com.h2ok.prannsss.app.ui.owner.expenses;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.ExpenseRepository;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.report.ExpenseDraftException;
import com.h2ok.prannsss.app.domain.report.ExpenseDraftValidator;
import com.h2ok.prannsss.app.domain.report.ExpenseSummary;
import com.h2ok.prannsss.app.domain.report.ReportRange;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;
import com.h2ok.prannsss.app.ui.common.PausableSource;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;

/**
 * State of the Expenses screen and its add or edit sheet: the month shown (this month by default,
 * never after it), the month's expenses joined with the automatic stock purchases, and the saves and
 * deletes. Writes need the internet, like the other owner forms.
 */
@HiltViewModel
public class ExpensesViewModel extends ViewModel implements ScreenVisibility {

    private final ExpenseRepository expenses;
    private final InventoryRepository inventory;
    private final NetworkStatus networkStatus;
    private final Clock clock;
    private final MutableLiveData<UiState<ExpensesContent>> state =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<YearMonth> month = new MutableLiveData<>();
    private final MutableLiveData<Boolean> canGoNext = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<ExpenseMessage>> messages = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<ExpenseMessage>> closeSheet = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<ExpenseMessage>> failures = new MutableLiveData<>();
    private final PausableSource<Result<List<Expense>>> expensesSubscription =
            new PausableSource<>(this::onExpenses);
    private final PausableSource<Result<List<StockMovement>>> stockSubscription =
            new PausableSource<>(this::onStockIns);

    @Nullable
    private List<Expense> latestExpenses;
    @Nullable
    private List<StockMovement> latestStockIns;
    private YearMonth selected;

    /**
     * Creates the view model and starts showing this month.
     *
     * @param expenses the expense store
     * @param inventory supplies the stock-ins that count as stock purchases
     * @param networkStatus tells whether a write can complete
     * @param clock tells today
     */
    @Inject
    public ExpensesViewModel(@NonNull ExpenseRepository expenses, @NonNull InventoryRepository inventory,
            @NonNull NetworkStatus networkStatus, @NonNull Clock clock) {
        this.expenses = Objects.requireNonNull(expenses, "expenses");
        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.selected = YearMonth.from(today());
        showSelectedMonth();
    }

    @Override
    protected void onCleared() {
        detach();
    }

    @Override
    public void onScreenShown() {
        expensesSubscription.resume();
        stockSubscription.resume();
    }

    @Override
    public void onScreenHidden() {
        expensesSubscription.pause();
        stockSubscription.pause();
    }

    /**
     * Returns the loading, failed or loaded month.
     *
     * @return the state
     */
    @NonNull
    public LiveData<UiState<ExpensesContent>> getState() {
        return state;
    }

    /**
     * Returns the month being shown.
     *
     * @return the month
     */
    @NonNull
    public LiveData<YearMonth> getMonth() {
        return month;
    }

    /**
     * Tells whether a later month than the one shown exists to go to.
     *
     * @return false while the month shown is the current month
     */
    @NonNull
    public LiveData<Boolean> getCanGoNext() {
        return canGoNext;
    }

    /**
     * Returns true while an expense is being saved or deleted.
     *
     * @return the flag
     */
    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /**
     * Returns one-shot results the screen shows as a message.
     *
     * @return the events
     */
    @NonNull
    public LiveData<ConsumableEvent<ExpenseMessage>> getMessages() {
        return messages;
    }

    /**
     * Emits once after a save or delete worked, so the sheet can close.
     *
     * @return the events
     */
    @NonNull
    public LiveData<ConsumableEvent<ExpenseMessage>> getCloseSheet() {
        return closeSheet;
    }

    /**
     * Returns one-shot failures to show inside the sheet.
     *
     * @return the events
     */
    @NonNull
    public LiveData<ConsumableEvent<ExpenseMessage>> getFailures() {
        return failures;
    }

    /** Clears results left over from an earlier sheet; the sheet calls it when it opens. */
    public void sheetOpened() {
        closeSheet.setValue(null);
        failures.setValue(null);
    }

    /** Shows the month before the one shown. */
    public void previousMonth() {
        selected = selected.minusMonths(1);
        showSelectedMonth();
    }

    /** Shows the month after the one shown; does nothing at the current month. */
    public void nextMonth() {
        if (!selected.isBefore(YearMonth.from(today()))) {
            return;
        }
        selected = selected.plusMonths(1);
        showSelectedMonth();
    }

    /** Starts listening again after a failure. */
    public void retry() {
        showSelectedMonth();
    }

    /**
     * Returns today in Manila.
     *
     * @return the date
     */
    @NonNull
    public LocalDate today() {
        return clock.instant().atZone(ReportRange.ZONE).toLocalDate();
    }

    /**
     * Finds a stored expense of the month shown.
     *
     * @param id the expense id, required
     * @return the expense, or null when it is not in the list (any more)
     */
    @Nullable
    public Expense findExpense(@NonNull String id) {
        Objects.requireNonNull(id, "id");
        if (latestExpenses != null) {
            for (Expense expense : latestExpenses) {
                if (expense.getId().equals(id)) {
                    return expense;
                }
            }
        }
        return null;
    }

    /**
     * Tells the screen that an automatic stock purchase line was tapped.
     */
    public void automaticLineTapped() {
        messages.setValue(new ConsumableEvent<>(ExpenseMessage.AUTOMATIC));
    }

    /**
     * Tells whether the sheet's fields differ from what the sheet opened with.
     *
     * @param editingId the id of the expense being edited, null when adding
     * @param date the chosen date, required
     * @param category the chosen category, null when none
     * @param amountCentavos the typed amount, null when empty
     * @param note the typed note, required
     * @return true when something changed
     */
    public boolean isDirty(@Nullable String editingId, @NonNull LocalDate date, @Nullable ExpenseCategory category,
            @Nullable Long amountCentavos, @NonNull String note) {
        Expense existing = editingId == null ? null : findExpense(editingId);
        DirtyTracker tracker = existing == null
                ? DirtyTracker.startingWith(today().toString(), "", "", "")
                : DirtyTracker.startingWith(existing.getDate().toString(), existing.getCategory().name(),
                        String.valueOf(existing.getAmountCentavos()),
                        ExpenseDraftValidator.normalizeNote(existing.getNote()));
        return tracker.isDirty(Objects.requireNonNull(date, "date").toString(),
                category == null ? "" : category.name(),
                amountCentavos == null ? "" : String.valueOf(amountCentavos),
                ExpenseDraftValidator.normalizeNote(Objects.requireNonNull(note, "note")));
    }

    /**
     * Checks the sheet's fields without saving.
     *
     * @param date the chosen date, required
     * @param category the chosen category, null when none
     * @param amountCentavos the typed amount, null when empty
     * @param note the typed note, required
     * @return the problems, each for its own field; empty when the expense is fine
     */
    @NonNull
    public Set<ExpenseFormError> check(@NonNull LocalDate date, @Nullable ExpenseCategory category,
            @Nullable Long amountCentavos, @NonNull String note) {
        Set<ExpenseFormError> errors = EnumSet.noneOf(ExpenseFormError.class);
        ExpenseCategory checked = category == null ? ExpenseCategory.ELECTRICITY : category;
        List<ExpenseDraftValidator.Problem> problems = ExpenseDraftValidator.validate(
                Objects.requireNonNull(date, "date"), checked, amountCentavos == null ? 0L : amountCentavos,
                Objects.requireNonNull(note, "note"), today());
        for (ExpenseDraftValidator.Problem problem : problems) {
            switch (problem) {
                case AMOUNT_NOT_POSITIVE:
                    errors.add(ExpenseFormError.AMOUNT_REQUIRED);
                    break;
                case AMOUNT_TOO_LARGE:
                    errors.add(ExpenseFormError.AMOUNT_TOO_LARGE);
                    break;
                case NOTE_REQUIRED:
                    errors.add(ExpenseFormError.NOTE_REQUIRED);
                    break;
                case NOTE_TOO_LONG:
                    errors.add(ExpenseFormError.NOTE_TOO_LONG);
                    break;
                case CATEGORY_NOT_ALLOWED:
                    errors.add(ExpenseFormError.CATEGORY_REQUIRED);
                    break;
                case DATE_IN_FUTURE:
                    errors.add(ExpenseFormError.DATE_IN_FUTURE);
                    break;
                default:
                    break;
            }
        }
        if (category == null) {
            errors.add(ExpenseFormError.CATEGORY_REQUIRED);
        }
        return errors;
    }

    /**
     * Checks the fields and saves the expense.
     *
     * @param editingId the id of the expense being edited, null when adding
     * @param date the chosen date, required
     * @param category the chosen category, null when none
     * @param amountCentavos the typed amount, null when empty
     * @param note the typed note, required
     * @return the field problems; empty when the save started (or failed outside the fields, see
     *         {@link #getFailures()})
     */
    @NonNull
    public Set<ExpenseFormError> save(@Nullable String editingId, @NonNull LocalDate date,
            @Nullable ExpenseCategory category, @Nullable Long amountCentavos, @NonNull String note) {
        Set<ExpenseFormError> errors = check(date, category, amountCentavos, note);
        if (!errors.isEmpty()) {
            return errors;
        }
        if (!networkStatus.isOnline()) {
            failures.setValue(new ConsumableEvent<>(ExpenseMessage.NEEDS_INTERNET));
            return errors;
        }
        Expense existing = editingId == null ? null : findExpense(editingId);
        if (editingId != null && existing == null) {
            failures.setValue(new ConsumableEvent<>(ExpenseMessage.NOT_FOUND));
            return errors;
        }
        Expense expense;
        try {
            expense = ExpenseDraftValidator.build(existing == null ? Expense.NEW_ID : existing.getId(), date,
                    Objects.requireNonNull(category, "category"), Objects.requireNonNull(amountCentavos, "amount"),
                    note, existing == null ? clock.instant() : existing.getCreatedAt(), clock);
        } catch (ExpenseDraftException e) {
            failures.setValue(new ConsumableEvent<>(ExpenseMessage.FAILED));
            return errors;
        }
        saving.setValue(true);
        ExpenseMessage success = existing == null ? ExpenseMessage.ADDED : ExpenseMessage.SAVED;
        expenses.save(expense, result -> finish(result.isSuccess(), result.isSuccess() ? null : result.getError(),
                success));
        return errors;
    }

    /**
     * Deletes an expense; the caller has asked "Are you sure?" already.
     *
     * @param id the expense id, required
     */
    public void delete(@NonNull String id) {
        Objects.requireNonNull(id, "id");
        if (!networkStatus.isOnline()) {
            failures.setValue(new ConsumableEvent<>(ExpenseMessage.NEEDS_INTERNET));
            return;
        }
        saving.setValue(true);
        expenses.delete(id, result -> finish(result.isSuccess(), result.isSuccess() ? null : result.getError(),
                ExpenseMessage.DELETED));
    }

    private void finish(boolean success, @Nullable AppError error,
            @NonNull ExpenseMessage message) {
        saving.setValue(false);
        if (success) {
            messages.setValue(new ConsumableEvent<>(message));
            closeSheet.setValue(new ConsumableEvent<>(message));
        } else if (error != null) {
            failures.setValue(new ConsumableEvent<>(ExpenseTexts.of(error)));
        }
    }

    private void showSelectedMonth() {
        detach();
        month.setValue(selected);
        canGoNext.setValue(selected.isBefore(YearMonth.from(today())));
        state.setValue(UiState.loading(null));
        latestExpenses = null;
        latestStockIns = null;
        ReportRange range = ReportRange.month(selected);
        expensesSubscription.attach(expenses.observeExpenses(range));
        stockSubscription.attach(inventory.observeStockInsBetween(range.getStart(), range.getEnd()));
    }

    private void detach() {
        expensesSubscription.detach();
        stockSubscription.detach();
    }

    private void onExpenses(Result<List<Expense>> result) {
        if (!result.isSuccess()) {
            state.setValue(UiState.error(result.getError(), null));
            return;
        }
        latestExpenses = result.getValue();
        publish();
    }

    private void onStockIns(Result<List<StockMovement>> result) {
        if (!result.isSuccess()) {
            state.setValue(UiState.error(result.getError(), null));
            return;
        }
        latestStockIns = result.getValue();
        publish();
    }

    private void publish() {
        if (latestExpenses == null || latestStockIns == null) {
            return;
        }
        ExpenseSummary summary = ExpenseSummary.of(new ArrayList<>(latestExpenses),
                new ArrayList<>(latestStockIns), ReportRange.month(selected));
        state.setValue(UiState.success(ExpensesContent.of(selected, summary)));
    }
}
