package com.h2ok.prannsss.app.ui.owner.expenses;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentOwnerExpensesBinding;
import com.h2ok.prannsss.app.ui.motion.ListMotion;
import com.h2ok.prannsss.app.domain.report.ExpenseSummary;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/** Renders {@link ExpensesViewModel} into the Expenses layout and forwards taps to a {@link Host}. */
public final class ExpensesScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /** Opens the add expense sheet. */
        void openAddExpense();

        /**
         * Opens the edit expense sheet.
         *
         * @param expenseId the expense to edit
         */
        void openEditExpense(@NonNull String expenseId);

        /**
         * Shows a short message.
         *
         * @param messageRes the words
         */
        void showMessage(@StringRes int messageRes);
    }

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US);

    private final FragmentOwnerExpensesBinding binding;
    private final ExpensesViewModel viewModel;
    private final Host host;
    private final ExpenseRowAdapter adapter;

    private ListMotion listMotion;

    private ExpensesScreen(FragmentOwnerExpensesBinding binding, ExpensesViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.adapter = new ExpenseRowAdapter(this::onLineClicked);
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentOwnerExpensesBinding binding, @NonNull ExpensesViewModel viewModel,
            @NonNull LifecycleOwner owner, @NonNull Host host) {
        new ExpensesScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"))
                .setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.expensesList.setAdapter(adapter);
        listMotion = ListMotion.attach(binding.expensesList, owner);
        binding.expensesPrevious.setOnClickListener(v -> viewModel.previousMonth());
        binding.expensesNext.setOnClickListener(v -> viewModel.nextMonth());
        binding.expensesRetry.setOnClickListener(v -> viewModel.retry());
        binding.expensesAddFab.setOnClickListener(v -> host.openAddExpense());
        viewModel.getMonth().observe(owner, this::renderMonth);
        viewModel.getCanGoNext().observe(owner, canGoNext -> {
            binding.expensesNext.setEnabled(Boolean.TRUE.equals(canGoNext));
            binding.expensesNext.setAlpha(Boolean.TRUE.equals(canGoNext) ? 1f : 0.38f);
        });
        viewModel.getState().observe(owner, this::render);
        viewModel.getMessages().observe(owner, event -> {
            ExpenseMessage message = event == null ? null : event.consume();
            if (message != null) {
                host.showMessage(ExpenseTexts.message(message));
            }
        });
    }

    private void onLineClicked(ExpenseSummary.Line line) {
        if (line.isAutomatic()) {
            viewModel.automaticLineTapped();
        } else {
            host.openEditExpense(line.getSourceId());
        }
    }

    private void renderMonth(YearMonth month) {
        binding.expensesMonth.setText(MONTH_FORMAT.format(month));
    }

    private void render(UiState<ExpensesContent> state) {
        ExpensesContent data = state.getData();
        boolean loading = state.isLoading() && data == null;
        boolean failed = state.getError() != null && data == null;
        binding.expensesLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.expensesError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (state.getError() != null) {
            binding.expensesErrorText.setText(ErrorMessages.messageFor(state.getError()));
        }
        boolean show = data != null;
        binding.expensesList.setVisibility(show && !data.isEmpty() ? View.VISIBLE : View.GONE);
        binding.expensesEmpty.setVisibility(show && data.isEmpty() ? View.VISIBLE : View.GONE);
        binding.expensesTotal.setVisibility(show ? View.VISIBLE : View.INVISIBLE);
        if (!show) {
            adapter.submitList(null);
            listMotion.onSubmitted();
            return;
        }
        binding.expensesTotal.setText(PesoFormatter.format(data.getTotalCentavos()));
        binding.expensesTotal.setContentDescription(binding.getRoot().getContext().getString(
                R.string.expenses_month_total_label, PesoFormatter.format(data.getTotalCentavos())));
        adapter.submitList(data.getItems());
        listMotion.onSubmitted();
    }
}
