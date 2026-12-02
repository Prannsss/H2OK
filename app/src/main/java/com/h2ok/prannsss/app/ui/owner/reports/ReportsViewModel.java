package com.h2ok.prannsss.app.ui.owner.reports;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.data.repo.ExpenseRepository;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.report.ExpenseSummary;
import com.h2ok.prannsss.app.domain.report.NetResult;
import com.h2ok.prannsss.app.domain.report.ReportCsv;
import com.h2ok.prannsss.app.domain.report.ReportLabels;
import com.h2ok.prannsss.app.domain.report.ReportRange;
import com.h2ok.prannsss.app.domain.report.ReportRangeException;
import com.h2ok.prannsss.app.domain.report.SalesReport;
import com.h2ok.prannsss.app.domain.report.UtangCollected;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.io.File;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

import javax.inject.Inject;

/**
 * State of the owner's Reports screen. The chosen {@link ReportRange} (this month at first) is kept
 * in the saved state; the orders, expenses, stock-ins and utang payments of that range are followed
 * live and worked out into a {@link ReportContent}. A source that fails is reported in
 * {@link ReportContent#getFailed()} while the rest stays on screen. {@link #export()} builds the CSV
 * and writes it through a {@link CsvExporter}; the screen shares the file.
 */
@HiltViewModel
public class ReportsViewModel extends ViewModel {

    /** Saved-state key: the kind of range. */
    static final String KEY_KIND = "reportKind";
    /** Saved-state key: the first day, as an epoch day. */
    static final String KEY_FROM = "reportFrom";
    /** Saved-state key: the last day, as an epoch day. */
    static final String KEY_TO = "reportTo";

    /** Why a custom range was refused. */
    public enum RangeProblem {
        /** The first day is after the last day. */
        FROM_AFTER_TO,
        /** The range is longer than {@link ReportRange#MAX_CUSTOM_DAYS} days. */
        TOO_LONG,
        /** The range ends after today. */
        IN_FUTURE
    }

    /** A result tagged with the range it was read for, so a late answer for an old range is ignored. */
    private static final class Tagged<T> {
        private final ReportRange range;
        private final Result<T> result;

        Tagged(ReportRange range, Result<T> result) {
            this.range = range;
            this.result = result;
        }
    }

    private final SavedStateHandle saved;
    private final ReportLabels labels;
    private final CsvExporter exporter;
    private final Clock clock;
    private final MutableLiveData<ReportRange> range = new MutableLiveData<>();
    private final MediatorLiveData<UiState<ReportContent>> state = new MediatorLiveData<>();
    private final MutableLiveData<ConsumableEvent<Result<File>>> exported = new MutableLiveData<>();

    @Nullable
    private Tagged<List<Order>> completed;
    @Nullable
    private Tagged<List<Order>> voided;
    @Nullable
    private Tagged<List<Expense>> expenses;
    @Nullable
    private Tagged<List<StockMovement>> stockIns;
    @Nullable
    private Tagged<List<CreditEntry>> payments;
    @Nullable
    private ReportContent content;

    /**
     * Creates the view model and starts following the data of the saved or default range.
     *
     * @param saved the saved state, holds the chosen range across rotation and process death
     * @param orders where the orders live
     * @param expenseRepository where the owner's expenses live
     * @param inventory where the stock movements live
     * @param customers where the utang payments live
     * @param labels the words used in the export
     * @param exporter writes the export file
     * @param clock tells what day it is
     */
    @Inject
    public ReportsViewModel(@NonNull SavedStateHandle saved, @NonNull OrderRepository orders,
            @NonNull ExpenseRepository expenseRepository, @NonNull InventoryRepository inventory,
            @NonNull CustomerRepository customers, @NonNull ReportLabels labels, @NonNull CsvExporter exporter,
            @NonNull Clock clock) {
        this.saved = Objects.requireNonNull(saved, "saved");
        this.labels = Objects.requireNonNull(labels, "labels");
        this.exporter = Objects.requireNonNull(exporter, "exporter");
        this.clock = Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(orders, "orders");
        Objects.requireNonNull(expenseRepository, "expenseRepository");
        Objects.requireNonNull(inventory, "inventory");
        Objects.requireNonNull(customers, "customers");
        range.setValue(restoreRange());
        state.setValue(UiState.loading(null));
        state.addSource(follow(r -> orders.observeCompletedBetween(r.getStart(), r.getEnd())), result -> {
            completed = result;
            publish();
        });
        state.addSource(follow(r -> orders.observeVoidedBetween(r.getStart(), r.getEnd())), result -> {
            voided = result;
            publish();
        });
        state.addSource(follow(expenseRepository::observeExpenses), result -> {
            expenses = result;
            publish();
        });
        state.addSource(follow(r -> inventory.observeStockInsBetween(r.getStart(), r.getEnd())), result -> {
            stockIns = result;
            publish();
        });
        state.addSource(follow(r -> customers.observeCreditPaymentsBetween(r.getStart(), r.getEnd())), result -> {
            payments = result;
            publish();
        });
    }

    /**
     * Returns the chosen range.
     *
     * @return live range
     */
    @NonNull
    public LiveData<ReportRange> getRange() {
        return range;
    }

    /**
     * Returns the screen state: loading, or the report (some parts may have failed).
     *
     * @return live state
     */
    @NonNull
    public LiveData<UiState<ReportContent>> getState() {
        return state;
    }

    /**
     * Fires once with the file of an export, or the error when it could not be written.
     *
     * @return live event
     */
    @NonNull
    public LiveData<ConsumableEvent<Result<File>>> getExported() {
        return exported;
    }

    /**
     * Switches to a day, week or month. The new range is the one that holds today when the current
     * range does, otherwise the one that holds the current first day.
     *
     * @param kind DAY, WEEK or MONTH
     * @throws IllegalArgumentException for CUSTOM (use {@link #setCustomRange})
     */
    public void selectKind(@NonNull ReportRange.Kind kind) {
        Objects.requireNonNull(kind, "kind");
        ReportRange current = currentRange();
        LocalDate today = today();
        LocalDate anchor = current.containsDate(today) ? today : current.getStartDate();
        switch (kind) {
            case DAY:
                setRange(ReportRange.day(anchor));
                break;
            case WEEK:
                setRange(ReportRange.week(anchor));
                break;
            case MONTH:
                setRange(ReportRange.month(YearMonth.from(anchor)));
                break;
            default:
                throw new IllegalArgumentException("Use setCustomRange for a custom range");
        }
    }

    /**
     * Tells whether the arrows work for the current range (not for a custom range).
     *
     * @return true for a day, week or month
     */
    public boolean canStep() {
        return currentRange().canStep();
    }

    /**
     * Tells whether the next period has begun: it does not start after today.
     *
     * @return true when {@link #next()} works
     */
    public boolean canGoNext() {
        ReportRange current = currentRange();
        return current.canStep() && !current.next().getStartDate().isAfter(today());
    }

    /** Moves to the period before the current one; does nothing for a custom range. */
    public void previous() {
        ReportRange current = currentRange();
        if (current.canStep()) {
            setRange(current.previous());
        }
    }

    /** Moves to the period after the current one; does nothing when it would start after today. */
    public void next() {
        if (canGoNext()) {
            setRange(currentRange().next());
        }
    }

    /**
     * Switches to a custom range.
     *
     * @param from the first day, required
     * @param to the last day, required
     * @return why the range was refused, or null when it was applied
     */
    @Nullable
    public RangeProblem setCustomRange(@NonNull LocalDate from, @NonNull LocalDate to) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (to.isAfter(today())) {
            return RangeProblem.IN_FUTURE;
        }
        try {
            setRange(ReportRange.custom(from, to));
        } catch (ReportRangeException e) {
            return e.getProblem() == ReportRangeException.Problem.TOO_LONG ? RangeProblem.TOO_LONG
                    : RangeProblem.FROM_AFTER_TO;
        }
        return null;
    }

    /**
     * Returns the latest day a custom range may end on: today.
     *
     * @return today in Manila
     */
    @NonNull
    public LocalDate getToday() {
        return today();
    }

    /** Reads all the sources again after an error. */
    public void retry() {
        completed = null;
        voided = null;
        expenses = null;
        stockIns = null;
        payments = null;
        content = null;
        state.setValue(UiState.loading(null));
        range.setValue(currentRange());
    }

    /**
     * Builds the CSV of the shown report and writes it to a file; the result arrives in
     * {@link #getExported()}. Does nothing unless the report has loaded without a failed source.
     */
    public void export() {
        ReportContent shown = content;
        if (shown == null || !shown.isExportable()) {
            return;
        }
        String text = ReportCsv.build(shown.getRange(), Objects.requireNonNull(shown.getSales(), "sales"),
                Objects.requireNonNull(shown.getUtang(), "utang"),
                Objects.requireNonNull(shown.getExpenses(), "expenses"),
                Objects.requireNonNull(shown.getNet(), "net"), shown.getOrders(), labels);
        Result<File> result;
        try {
            result = Result.success(exporter.export(ReportCsv.fileName(shown.getRange()), text));
        } catch (IOException e) {
            result = Result.failure(new AppError(AppError.Kind.UNKNOWN, "The report file could not be written", e));
        }
        exported.setValue(new ConsumableEvent<>(result));
    }

    private <T> LiveData<Tagged<T>> follow(Function<ReportRange, LiveData<Result<T>>> factory) {
        return Transformations.switchMap(range, r -> Transformations.map(factory.apply(r),
                result -> new Tagged<>(r, result)));
    }

    private ReportRange currentRange() {
        return Objects.requireNonNull(range.getValue(), "range");
    }

    private LocalDate today() {
        return clock.instant().atZone(ReportRange.ZONE).toLocalDate();
    }

    private void setRange(ReportRange next) {
        saved.set(KEY_KIND, next.getKind().name());
        saved.set(KEY_FROM, next.getStartDate().toEpochDay());
        saved.set(KEY_TO, next.getEndDate().toEpochDay());
        content = null;
        state.setValue(UiState.loading(null));
        range.setValue(next);
    }

    private ReportRange restoreRange() {
        String kind = saved.get(KEY_KIND);
        Long from = saved.get(KEY_FROM);
        Long to = saved.get(KEY_TO);
        LocalDate today = today();
        if (kind != null && from != null && to != null) {
            try {
                LocalDate start = LocalDate.ofEpochDay(from);
                LocalDate end = LocalDate.ofEpochDay(to);
                ReportRange restored;
                switch (ReportRange.Kind.valueOf(kind)) {
                    case DAY:
                        restored = ReportRange.day(start);
                        break;
                    case WEEK:
                        restored = ReportRange.week(start);
                        break;
                    case MONTH:
                        restored = ReportRange.month(YearMonth.from(start));
                        break;
                    default:
                        restored = ReportRange.custom(start, end);
                        break;
                }
                boolean future = restored.getKind() == ReportRange.Kind.CUSTOM
                        ? end.isAfter(today) : restored.getStartDate().isAfter(today);
                if (!future) {
                    return restored;
                }
            } catch (IllegalArgumentException | java.time.DateTimeException e) {
                // A damaged saved state: fall back to this month below.
                saved.remove(KEY_KIND);
            }
        }
        return ReportRange.month(YearMonth.from(today));
    }

    private void publish() {
        ReportRange current = currentRange();
        if (!isFor(completed, current) || !isFor(voided, current) || !isFor(expenses, current)
                || !isFor(stockIns, current) || !isFor(payments, current)) {
            return;
        }
        Set<ReportSource> failed = EnumSet.noneOf(ReportSource.class);
        SalesReport sales = null;
        List<Order> orders = new ArrayList<>();
        if (completed.result.isSuccess() && voided.result.isSuccess()) {
            Map<String, Order> merged = new LinkedHashMap<>();
            for (Order order : Objects.requireNonNull(completed.result.getValue(), "completed")) {
                merged.put(order.getId(), order);
            }
            for (Order order : Objects.requireNonNull(voided.result.getValue(), "voided")) {
                merged.put(order.getId(), order);
            }
            orders.addAll(merged.values());
            sales = SalesReport.of(orders, current);
        } else {
            failed.add(ReportSource.SALES);
        }
        ExpenseSummary expenseSummary = null;
        if (expenses.result.isSuccess() && stockIns.result.isSuccess()) {
            expenseSummary = ExpenseSummary.of(Objects.requireNonNull(expenses.result.getValue(), "expenses"),
                    Objects.requireNonNull(stockIns.result.getValue(), "stockIns"), current);
        } else {
            failed.add(ReportSource.EXPENSES);
        }
        UtangCollected utang = null;
        if (payments.result.isSuccess()) {
            utang = UtangCollected.of(Objects.requireNonNull(payments.result.getValue(), "payments"), current);
        } else {
            failed.add(ReportSource.UTANG);
        }
        NetResult net = sales != null && expenseSummary != null ? NetResult.of(sales, expenseSummary) : null;
        content = new ReportContent(current, sales, utang, expenseSummary, net, orders, failed);
        state.setValue(UiState.success(content));
    }

    private static boolean isFor(@Nullable Tagged<?> tagged, ReportRange current) {
        return tagged != null && tagged.range.equals(current);
    }

}
