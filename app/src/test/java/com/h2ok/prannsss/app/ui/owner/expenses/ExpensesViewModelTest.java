package com.h2ok.prannsss.app.ui.owner.expenses;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeExpenseRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.owner.dashboard.MutableClock;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.EnumSet;
import java.util.Set;

public class ExpensesViewModelTest {

    /** 2026-12-02 09:00 in Manila. */
    private static final Instant NOW = Instant.parse("2026-12-02T01:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private MutableClock clock;
    private FakeExpenseRepository expenses;
    private FakeInventoryRepository inventory;
    private FakeNetworkStatus network;
    private UiState<ExpensesContent> latest;
    private ExpenseMessage lastMessage;
    private ExpenseMessage lastFailure;
    private boolean sheetClosed;

    @Before
    public void setUp() {
        clock = new MutableClock(NOW);
        expenses = new FakeExpenseRepository(clock);
        inventory = new FakeInventoryRepository();
        network = new FakeNetworkStatus();
        inventory.putItem(InventoryItem.of("caps", "Caps", QuantityUnit.PIECES, Quantity.ofUnits(10),
                Quantity.ofUnits(5), null));
    }

    private ExpensesViewModel open() {
        ExpensesViewModel viewModel = new ExpensesViewModel(expenses, inventory, network, clock);
        viewModel.getState().observeForever(state -> latest = state);
        viewModel.getMessages().observeForever(consume(m -> lastMessage = m));
        viewModel.getFailures().observeForever(consume(m -> lastFailure = m));
        viewModel.getCloseSheet().observeForever(consume(m -> sheetClosed = true));
        return viewModel;
    }

    private static Observer<ConsumableEvent<ExpenseMessage>> consume(
            java.util.function.Consumer<ExpenseMessage> action) {
        return event -> {
            ExpenseMessage message = event == null ? null : event.consume();
            if (message != null) {
                action.accept(message);
            }
        };
    }

    private static Expense expense(String id, String date, ExpenseCategory category, long amount, String note) {
        return new Expense.Builder().id(id).date(LocalDate.parse(date)).category(category).amountCentavos(amount)
                .note(note).createdAt(NOW).updatedAt(NOW).build();
    }

    private ExpensesContent data() {
        assertNotNull(latest);
        assertEquals(UiState.Status.SUCCESS, latest.getStatus());
        return latest.getData();
    }

    private void stockIn(String id, String at, long cost) {
        inventory.record(StockMovement.stockIn("caps", Quantity.ofUnits(10), cost, Instant.parse(at), "Supplier")
                .withId(id), result -> { });
    }

    // ---- Month navigation ----

    @Test
    public void startsOnThisMonthAndCannotGoToTheFuture() {
        ExpensesViewModel viewModel = open();

        assertEquals(YearMonth.of(2026, 12), viewModel.getMonth().getValue());
        assertFalse(viewModel.getCanGoNext().getValue());
        viewModel.nextMonth();
        assertEquals(YearMonth.of(2026, 12), viewModel.getMonth().getValue());
    }

    @Test
    public void previousThenNextMovesOneMonthEachAndStopsAtTheCurrentMonth() {
        ExpensesViewModel viewModel = open();

        viewModel.previousMonth();
        assertEquals(YearMonth.of(2026, 11), viewModel.getMonth().getValue());
        assertTrue(viewModel.getCanGoNext().getValue());

        viewModel.previousMonth();
        assertEquals(YearMonth.of(2026, 10), viewModel.getMonth().getValue());

        viewModel.nextMonth();
        viewModel.nextMonth();
        assertEquals(YearMonth.of(2026, 12), viewModel.getMonth().getValue());
        assertFalse(viewModel.getCanGoNext().getValue());
    }

    @Test
    public void eachMonthShowsOnlyItsOwnExpenses() {
        expenses.putExpense(expense("e1", "2026-12-01", ExpenseCategory.RENT, 800_000L, null));
        expenses.putExpense(expense("e2", "2026-11-20", ExpenseCategory.ELECTRICITY, 250_000L, null));
        ExpensesViewModel viewModel = open();

        assertEquals(800_000L, data().getTotalCentavos());
        viewModel.previousMonth();
        assertEquals(250_000L, data().getTotalCentavos());
        assertEquals(YearMonth.of(2026, 11), data().getMonth());
    }

    @Test
    public void aMonthWithNothingIsEmpty() {
        open();

        assertTrue(data().isEmpty());
        assertEquals(0L, data().getTotalCentavos());
    }

    // ---- List and totals ----

    @Test
    public void totalIncludesTheAutomaticStockPurchases() {
        expenses.putExpense(expense("e1", "2026-12-01", ExpenseCategory.RENT, 800_000L, "December"));
        stockIn("m1", "2026-12-01T02:00:00Z", 100_000L);
        open();

        assertEquals(900_000L, data().getTotalCentavos());
        assertEquals(3, data().getItems().size());
        assertTrue(data().getItems().get(0).isHeader());
        assertEquals(900_000L, data().getItems().get(0).getDayTotalCentavos());
        boolean sawAutomatic = false;
        for (ExpenseListItem item : data().getItems()) {
            if (!item.isHeader() && item.getLine().isAutomatic()) {
                sawAutomatic = true;
                assertEquals(ExpenseCategory.STOCK_PURCHASES, item.getLine().getCategory());
            }
        }
        assertTrue(sawAutomatic);
    }

    @Test
    public void linesAreGroupedByDateNewestFirst() {
        expenses.putExpense(expense("e1", "2026-12-01", ExpenseCategory.RENT, 100L, null));
        expenses.putExpense(expense("e2", "2026-12-02", ExpenseCategory.SUPPLIES, 200L, null));
        expenses.putExpense(expense("e3", "2026-12-02", ExpenseCategory.OTHER, 300L, "Misc"));
        open();

        assertEquals(5, data().getItems().size());
        assertEquals(LocalDate.of(2026, 12, 2), data().getItems().get(0).getDate());
        assertTrue(data().getItems().get(0).isHeader());
        assertEquals(500L, data().getItems().get(0).getDayTotalCentavos());
        assertFalse(data().getItems().get(1).isHeader());
        assertFalse(data().getItems().get(2).isHeader());
        assertTrue(data().getItems().get(3).isHeader());
        assertEquals(LocalDate.of(2026, 12, 1), data().getItems().get(3).getDate());
    }

    @Test
    public void tappingAnAutomaticLineSaysItWasRecordedFromStockIn() {
        ExpensesViewModel viewModel = open();

        viewModel.automaticLineTapped();

        assertEquals(ExpenseMessage.AUTOMATIC, lastMessage);
    }

    // ---- Add, edit, delete ----

    @Test
    public void addingSavesTheExpenseAndClosesTheSheet() {
        ExpensesViewModel viewModel = open();

        Set<ExpenseFormError> errors = viewModel.save(null, TODAY, ExpenseCategory.ELECTRICITY, 250_000L, "  Meralco  ");

        assertTrue(errors.isEmpty());
        Expense saved = expenses.getExpense("expense1");
        assertNotNull(saved);
        assertEquals(250_000L, saved.getAmountCentavos());
        assertEquals("Meralco", saved.getNote());
        assertEquals(ExpenseMessage.ADDED, lastMessage);
        assertTrue(sheetClosed);
        assertEquals(250_000L, data().getTotalCentavos());
        assertFalse(viewModel.getSaving().getValue());
    }

    @Test
    public void editingChangesTheStoredExpenseAndKeepsItsCreationTime() {
        Expense original = expense("e1", "2026-12-01", ExpenseCategory.RENT, 800_000L, null);
        expenses.putExpense(original);
        ExpensesViewModel viewModel = open();

        Set<ExpenseFormError> errors = viewModel.save("e1", TODAY, ExpenseCategory.SALARIES, 900_000L, "Helper");

        assertTrue(errors.isEmpty());
        Expense stored = expenses.getExpense("e1");
        assertEquals(ExpenseCategory.SALARIES, stored.getCategory());
        assertEquals(900_000L, stored.getAmountCentavos());
        assertEquals(TODAY, stored.getDate());
        assertEquals(original.getCreatedAt(), stored.getCreatedAt());
        assertEquals(ExpenseMessage.SAVED, lastMessage);
        assertEquals(1, expenses.getAll().size());
    }

    @Test
    public void deletingRemovesTheExpenseAndClosesTheSheet() {
        expenses.putExpense(expense("e1", "2026-12-01", ExpenseCategory.RENT, 800_000L, null));
        ExpensesViewModel viewModel = open();

        viewModel.delete("e1");

        assertNull(expenses.getExpense("e1"));
        assertEquals(ExpenseMessage.DELETED, lastMessage);
        assertTrue(sheetClosed);
        assertTrue(data().isEmpty());
    }

    // ---- Validation ----

    @Test
    public void aMissingOrZeroAmountIsAFieldError() {
        ExpensesViewModel viewModel = open();

        assertEquals(EnumSet.of(ExpenseFormError.AMOUNT_REQUIRED),
                viewModel.save(null, TODAY, ExpenseCategory.RENT, null, ""));
        assertEquals(EnumSet.of(ExpenseFormError.AMOUNT_REQUIRED),
                viewModel.save(null, TODAY, ExpenseCategory.RENT, 0L, ""));
        assertTrue(expenses.getAll().isEmpty());
    }

    @Test
    public void theLargestAmountIsAcceptedAndOneCentavoMoreIsNot() {
        ExpensesViewModel viewModel = open();

        assertTrue(viewModel.check(TODAY, ExpenseCategory.RENT, 99_999_999_999L, "").isEmpty());
        assertEquals(EnumSet.of(ExpenseFormError.AMOUNT_TOO_LARGE),
                viewModel.check(TODAY, ExpenseCategory.RENT, 100_000_000_000L, ""));
    }

    @Test
    public void noCategoryIsAFieldError() {
        ExpensesViewModel viewModel = open();

        assertEquals(EnumSet.of(ExpenseFormError.CATEGORY_REQUIRED),
                viewModel.save(null, TODAY, null, 100L, ""));
    }

    @Test
    public void otherNeedsANoteButTheOtherCategoriesDoNot() {
        ExpensesViewModel viewModel = open();

        assertEquals(EnumSet.of(ExpenseFormError.NOTE_REQUIRED),
                viewModel.save(null, TODAY, ExpenseCategory.OTHER, 100L, "   "));
        assertTrue(viewModel.save(null, TODAY, ExpenseCategory.OTHER, 100L, "Bank fee").isEmpty());
        assertTrue(viewModel.save(null, TODAY, ExpenseCategory.RENT, 100L, "").isEmpty());
    }

    @Test
    public void aNoteOverTwoHundredCharactersIsAFieldError() {
        ExpensesViewModel viewModel = open();

        assertTrue(viewModel.check(TODAY, ExpenseCategory.RENT, 100L, "x".repeat(200)).isEmpty());
        assertEquals(EnumSet.of(ExpenseFormError.NOTE_TOO_LONG),
                viewModel.check(TODAY, ExpenseCategory.RENT, 100L, "x".repeat(201)));
    }

    @Test
    public void aFutureDateIsAFieldErrorButTodayIsFine() {
        ExpensesViewModel viewModel = open();

        assertEquals(EnumSet.of(ExpenseFormError.DATE_IN_FUTURE),
                viewModel.check(TODAY.plusDays(1), ExpenseCategory.RENT, 100L, ""));
        assertTrue(viewModel.check(TODAY, ExpenseCategory.RENT, 100L, "").isEmpty());
    }

    @Test
    public void severalProblemsAreReportedTogether() {
        ExpensesViewModel viewModel = open();

        assertEquals(EnumSet.of(ExpenseFormError.AMOUNT_REQUIRED, ExpenseFormError.NOTE_REQUIRED,
                ExpenseFormError.DATE_IN_FUTURE),
                viewModel.save(null, TODAY.plusDays(2), ExpenseCategory.OTHER, null, ""));
    }

    // ---- Failures ----

    @Test
    public void offlineASaveIsRefusedAndNothingIsWritten() {
        ExpensesViewModel viewModel = open();
        network.setOnline(false);

        Set<ExpenseFormError> errors = viewModel.save(null, TODAY, ExpenseCategory.RENT, 100L, "");

        assertTrue(errors.isEmpty());
        assertEquals(ExpenseMessage.NEEDS_INTERNET, lastFailure);
        assertTrue(expenses.getAll().isEmpty());
        assertFalse(sheetClosed);
    }

    @Test
    public void offlineADeleteIsRefused() {
        expenses.putExpense(expense("e1", "2026-12-01", ExpenseCategory.RENT, 800_000L, null));
        ExpensesViewModel viewModel = open();
        network.setOnline(false);

        viewModel.delete("e1");

        assertEquals(ExpenseMessage.NEEDS_INTERNET, lastFailure);
        assertNotNull(expenses.getExpense("e1"));
    }

    @Test
    public void aFailedWriteStaysInTheSheetWithAMessage() {
        ExpensesViewModel viewModel = open();
        expenses.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));

        viewModel.save(null, TODAY, ExpenseCategory.RENT, 100L, "");

        assertEquals(ExpenseMessage.FAILED, lastFailure);
        assertFalse(sheetClosed);
        assertFalse(viewModel.getSaving().getValue());
    }

    @Test
    public void editingAnExpenseThatIsGoneReportsNotFound() {
        ExpensesViewModel viewModel = open();

        viewModel.save("gone", TODAY, ExpenseCategory.RENT, 100L, "");

        assertEquals(ExpenseMessage.NOT_FOUND, lastFailure);
    }

    // ---- Discard detection ----

    @Test
    public void anUntouchedAddSheetIsNotDirty() {
        ExpensesViewModel viewModel = open();

        assertFalse(viewModel.isDirty(null, TODAY, null, null, ""));
    }

    @Test
    public void anyChangeToAnAddSheetIsDirty() {
        ExpensesViewModel viewModel = open();

        assertTrue(viewModel.isDirty(null, TODAY, null, 100L, ""));
        assertTrue(viewModel.isDirty(null, TODAY, ExpenseCategory.RENT, null, ""));
        assertTrue(viewModel.isDirty(null, TODAY.minusDays(1), null, null, ""));
        assertTrue(viewModel.isDirty(null, TODAY, null, null, "hello"));
    }

    @Test
    public void anEditSheetIsDirtyOnlyWhenAFieldDiffersFromTheStoredExpense() {
        expenses.putExpense(expense("e1", "2026-12-01", ExpenseCategory.RENT, 800_000L, "Dec rent"));
        ExpensesViewModel viewModel = open();
        LocalDate date = LocalDate.of(2026, 12, 1);

        assertFalse(viewModel.isDirty("e1", date, ExpenseCategory.RENT, 800_000L, "Dec rent"));
        assertFalse("spacing alone is not a change",
                viewModel.isDirty("e1", date, ExpenseCategory.RENT, 800_000L, "  Dec   rent "));
        assertTrue(viewModel.isDirty("e1", date, ExpenseCategory.RENT, 800_001L, "Dec rent"));
        assertTrue(viewModel.isDirty("e1", date, ExpenseCategory.SUPPLIES, 800_000L, "Dec rent"));
        assertTrue(viewModel.isDirty("e1", date, ExpenseCategory.RENT, 800_000L, "Dec rent 2"));
        assertTrue(viewModel.isDirty("e1", TODAY, ExpenseCategory.RENT, 800_000L, "Dec rent"));
    }
}
