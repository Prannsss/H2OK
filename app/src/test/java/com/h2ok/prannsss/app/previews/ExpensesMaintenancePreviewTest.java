package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.os.Looper;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeExpenseRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeMaintenanceRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.databinding.FragmentOwnerExpensesBinding;
import com.h2ok.prannsss.app.databinding.FragmentOwnerMaintenanceBinding;
import com.h2ok.prannsss.app.databinding.SheetExpenseBinding;
import com.h2ok.prannsss.app.databinding.SheetMaintenanceTaskBinding;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.ui.owner.dashboard.MutableClock;
import com.h2ok.prannsss.app.ui.owner.expenses.ExpenseCategoryChips;
import com.h2ok.prannsss.app.ui.owner.expenses.ExpensesScreen;
import com.h2ok.prannsss.app.ui.owner.expenses.ExpensesViewModel;
import com.h2ok.prannsss.app.ui.owner.maintenance.MaintenanceScreen;
import com.h2ok.prannsss.app.ui.owner.maintenance.MaintenanceViewModel;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.time.Instant;
import java.time.LocalDate;

/** Stage 8 previews of the owner Expenses and Maintenance screens and their sheets. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class ExpensesMaintenancePreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    /** 2026-12-02 09:00 in Manila. */
    private static final Instant NOW = Instant.parse("2026-12-02T01:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);
    private static final float BIG_FONT_SCALE = 2.0f;

    // ---- Expenses ----

    @Test
    public void expensesLight() throws Exception {
        renderExpenses("", "owner_expenses_light");
    }

    @Test
    public void expensesDark() throws Exception {
        renderExpenses("+night", "owner_expenses_dark");
    }

    @Test
    public void expensesFont200Light() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderExpenses("", "owner_expenses_font200_light");
    }

    @Test
    public void expenseAddLight() throws Exception {
        renderExpenseSheet("", "owner_expense_add_light");
    }

    @Test
    public void expenseAddDark() throws Exception {
        renderExpenseSheet("+night", "owner_expense_add_dark");
    }

    @Test
    public void expenseAddFont200Light() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderExpenseSheet("", "owner_expense_add_font200_light");
    }

    // ---- Maintenance ----

    @Test
    public void maintenanceOverdueLight() throws Exception {
        renderMaintenance("", "owner_maintenance_overdue_light");
    }

    @Test
    public void maintenanceOverdueDark() throws Exception {
        renderMaintenance("+night", "owner_maintenance_overdue_dark");
    }

    @Test
    public void maintenanceFont200Light() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderMaintenance("", "owner_maintenance_font200_light");
    }

    @Test
    public void maintenanceEditLight() throws Exception {
        renderTaskSheet("", "owner_maintenance_edit_light");
    }

    // ---- Rendering ----

    private void renderExpenses(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        MutableClock clock = new MutableClock(NOW);
        FakeExpenseRepository expenses = new FakeExpenseRepository(clock);
        expenses.putExpense(expense("e1", "2026-12-02", ExpenseCategory.ELECTRICITY, 325_000L,
                "Meralco bill for November"));
        expenses.putExpense(expense("e2", "2026-12-02", ExpenseCategory.OTHER, 45_000L, "Bank transfer fee"));
        expenses.putExpense(expense("e3", "2026-12-01", ExpenseCategory.RENT, 800_000L, null));
        expenses.putExpense(expense("e4", "2026-12-01", ExpenseCategory.FUEL_DELIVERY, 120_000L,
                "Tricycle fuel and a very long note that should wrap onto a second line and then stop"));
        FakeInventoryRepository inventory = new FakeInventoryRepository();
        inventory.putItem(InventoryItem.of("caps", "Caps", QuantityUnit.PIECES, Quantity.ofUnits(10),
                Quantity.ofUnits(5), null));
        inventory.record(StockMovement.stockIn("caps", Quantity.ofUnits(200), 680_000L,
                Instant.parse("2026-12-01T02:00:00Z"), "Supplier").withId("m1"), result -> { });
        ExpensesViewModel viewModel = new ExpensesViewModel(expenses, inventory, new FakeNetworkStatus(), clock);
        Activity context = attached();
        FragmentOwnerExpensesBinding binding = FragmentOwnerExpensesBinding.inflate(LayoutInflater.from(context));
        ExpensesScreen.bind(binding, viewModel, startedOwner(), new ExpensesScreen.Host() {
            @Override
            public void openAddExpense() {
            }

            @Override
            public void openEditExpense(@NonNull String expenseId) {
            }

            @Override
            public void showMessage(int messageRes) {
            }
        });
        show(context, binding.getRoot());
        save(binding.getRoot(), context, surface(context), name);
    }

    private void renderExpenseSheet(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetExpenseBinding binding = SheetExpenseBinding.inflate(LayoutInflater.from(context));
        ExpenseCategoryChips.populate(binding.expenseSheetCategories, null);
        ExpenseCategoryChips.select(binding.expenseSheetCategories, ExpenseCategory.OTHER);
        binding.expenseSheetAmount.setCentavos(45_000L);
        binding.expenseSheetDateInput.setText(context.getString(R.string.expense_sheet_date_today, "Dec 2, 2026"));
        binding.expenseSheetNoteLayout.setHint(context.getString(R.string.expense_sheet_note_required));
        binding.expenseSheetNoteLayout.setError(context.getString(R.string.expense_error_note_required));
        show(context, binding.getRoot());
        save(binding.getRoot(), context, sheetSurface(context), name);
    }

    private void renderMaintenance(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        MutableClock clock = new MutableClock(NOW);
        FakeMaintenanceRepository maintenance = new FakeMaintenanceRepository(clock);
        maintenance.putTask(task("t1", "Filter change", 30, null, TODAY.minusDays(1), "Use the big cartridge"));
        maintenance.putTask(task("t2", "Sanitation", 7, TODAY.minusDays(4), TODAY.plusDays(3), null));
        maintenance.putTask(task("t3", "UV lamp check", 90, TODAY.minusDays(20), LocalDate.of(2027, 2, 20), null));
        MaintenanceViewModel viewModel = new MaintenanceViewModel(maintenance, new FakeNetworkStatus(), clock);
        Activity context = attached();
        FragmentOwnerMaintenanceBinding binding = FragmentOwnerMaintenanceBinding.inflate(
                LayoutInflater.from(context));
        MaintenanceScreen.bind(binding, viewModel, startedOwner(), new MaintenanceScreen.Host() {
            @Override
            public void openAddTask() {
            }

            @Override
            public void openEditTask(@NonNull String taskId) {
            }

            @Override
            public void showMessage(@NonNull String text) {
            }
        });
        show(context, binding.getRoot());
        save(binding.getRoot(), context, surface(context), name);
    }

    private void renderTaskSheet(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetMaintenanceTaskBinding binding = SheetMaintenanceTaskBinding.inflate(LayoutInflater.from(context));
        binding.maintenanceSheetTitle.setText(R.string.maintenance_sheet_title_edit);
        binding.maintenanceSheetNameInput.setText("Filter change");
        binding.maintenanceSheetIntervalInput.setText("0");
        binding.maintenanceSheetIntervalLayout.setError(context.getString(R.string.maintenance_error_interval_range));
        binding.maintenanceSheetDelete.setVisibility(View.VISIBLE);
        show(context, binding.getRoot());
        save(binding.getRoot(), context, sheetSurface(context), name);
    }

    // ---- Data ----

    private static Expense expense(String id, String date, ExpenseCategory category, long amount, String note) {
        return new Expense.Builder().id(id).date(LocalDate.parse(date)).category(category).amountCentavos(amount)
                .note(note).createdAt(NOW).updatedAt(NOW).build();
    }

    private static MaintenanceTask task(String id, String name, int days, LocalDate lastDone, LocalDate nextDue,
            String note) {
        return new MaintenanceTask.Builder().id(id).name(name).intervalDays(days).lastDone(lastDone)
                .nextDue(nextDue).note(note).createdAt(NOW).updatedAt(NOW).build();
    }

    // ---- Helpers ----

    private static void save(View root, Context context, int background, String name) throws Exception {
        int width = context.getResources().getDisplayMetrics().widthPixels;
        assertTrue(PreviewRenderer.renderFullHeight(root, width, background, name).exists());
    }

    private static void applyQualifiers(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
    }

    private static Activity attached() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        return activity;
    }

    private static void show(Activity activity, View root) {
        activity.setContentView(root);
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2));
    }

    private static int surface(Context context) {
        return resolve(context, com.google.android.material.R.attr.colorSurface);
    }

    private static int sheetSurface(Context context) {
        return resolve(context, com.google.android.material.R.attr.colorSurfaceContainerLow);
    }

    private static int resolve(Context context, int attr) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attr, value, true);
        return value.data;
    }

    private static LifecycleOwner startedOwner() {
        return new LifecycleOwner() {
            private final LifecycleRegistry registry = new LifecycleRegistry(this);

            {
                registry.setCurrentState(Lifecycle.State.RESUMED);
            }

            @NonNull
            @Override
            public Lifecycle getLifecycle() {
                return registry;
            }
        };
    }
}
