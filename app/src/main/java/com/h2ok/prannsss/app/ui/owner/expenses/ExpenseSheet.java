package com.h2ok.prannsss.app.ui.owner.expenses;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointBackward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetExpenseBinding;
import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;
import com.h2ok.prannsss.app.ui.components.GuardedSheetFragment;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;

/**
 * Bottom sheet to add or edit an expense: amount, category chips (manual categories only), a date
 * that cannot be in the future and a note that Other requires. Saving needs no confirmation; delete
 * and discarding unsaved edits ask "Are you sure?".
 */
public class ExpenseSheet extends GuardedSheetFragment {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "ExpenseSheet";
    /** Argument that holds the id of the expense to edit; missing when adding. */
    public static final String ARG_EXPENSE_ID = "expenseId";

    private static final String PICKER_TAG = "ExpenseDatePicker";
    private static final String STATE_DATE = "date";
    private static final String STATE_CATEGORY = "category";
    private static final String DATE_PATTERN = "MMM d, yyyy";

    private final DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern(DATE_PATTERN, Locale.US);

    private SheetExpenseBinding binding;
    private ExpensesViewModel viewModel;
    @Nullable
    private String editingId;
    private LocalDate date;

    /**
     * Creates the sheet.
     *
     * @param expenseId the expense to edit, null to add a new one
     * @return the sheet
     */
    @NonNull
    public static ExpenseSheet newInstance(@Nullable String expenseId) {
        ExpenseSheet sheet = new ExpenseSheet();
        if (expenseId != null) {
            Bundle args = new Bundle();
            args.putString(ARG_EXPENSE_ID, expenseId);
            sheet.setArguments(args);
        }
        return sheet;
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetExpenseBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireParentFragment()).get(ExpensesViewModel.class);
        viewModel.sheetOpened();
        editingId = getArguments() == null ? null : getArguments().getString(ARG_EXPENSE_ID);
        Expense existing = editingId == null ? null : viewModel.findExpense(editingId);
        ExpenseCategoryChips.populate(binding.expenseSheetCategories, this::onCategoryChosen);
        if (savedInstanceState != null) {
            date = LocalDate.ofEpochDay(savedInstanceState.getLong(STATE_DATE));
            String saved = savedInstanceState.getString(STATE_CATEGORY);
            ExpenseCategoryChips.select(binding.expenseSheetCategories,
                    saved == null ? null : ExpenseCategory.valueOf(saved));
        } else if (existing != null) {
            date = existing.getDate();
            binding.expenseSheetAmount.setCentavos(existing.getAmountCentavos());
            ExpenseCategoryChips.select(binding.expenseSheetCategories, existing.getCategory());
            binding.expenseSheetNoteInput.setText(existing.getNote());
        } else {
            date = viewModel.today();
        }
        boolean editing = existing != null;
        binding.expenseSheetTitle.setText(editing ? R.string.expense_sheet_title_edit
                : R.string.expense_sheet_title_add);
        binding.expenseSheetDelete.setVisibility(editing ? View.VISIBLE : View.GONE);
        refreshNoteHint();
        showDate();
        binding.expenseSheetDateInput.setOnClickListener(v -> pickDate());
        binding.expenseSheetDateLayout.setEndIconOnClickListener(v -> pickDate());
        binding.expenseSheetAmount.setOnAmountChangedListener(amount -> {
            binding.expenseSheetAmount.setErrorText(null);
            refreshGuard();
        });
        binding.expenseSheetNoteInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // Only the change matters.
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                binding.expenseSheetNoteLayout.setError(null);
                refreshGuard();
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                // Only the change matters.
            }
        });
        guardUnsavedChanges(() -> viewModel.isDirty(editingId, date,
                ExpenseCategoryChips.selected(binding.expenseSheetCategories),
                binding.expenseSheetAmount.getCentavosOrNull(), textOf(binding.expenseSheetNoteInput)));
        binding.expenseSheetCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.expenseSheetSave.setOnClickListener(v -> submit());
        binding.expenseSheetDelete.setOnClickListener(v -> askDelete());
        reattachPickerListener();
        observeViewModel();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_DATE, date.toEpochDay());
        ExpenseCategory category = ExpenseCategoryChips.selected(binding.expenseSheetCategories);
        if (category != null) {
            outState.putString(STATE_CATEGORY, category.name());
        }
    }

    private void onCategoryChosen(@NonNull ExpenseCategory category) {
        binding.expenseSheetCategoryError.setVisibility(View.GONE);
        refreshNoteHint();
        refreshGuard();
    }

    private void refreshNoteHint() {
        ExpenseCategory category = ExpenseCategoryChips.selected(binding.expenseSheetCategories);
        boolean required = category != null && category.requiresNote();
        binding.expenseSheetNoteLayout.setHint(getString(required ? R.string.expense_sheet_note_required
                : R.string.expense_sheet_note));
    }

    private void showDate() {
        String text = dateFormat.format(date);
        binding.expenseSheetDateInput.setText(date.equals(viewModel.today())
                ? getString(R.string.expense_sheet_date_today, text) : text);
        binding.expenseSheetDateLayout.setError(null);
    }

    private void pickDate() {
        long todayMillis = viewModel.today().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        long selected = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        CalendarConstraints constraints = new CalendarConstraints.Builder()
                .setOpenAt(selected)
                .setEnd(todayMillis)
                .setValidator(DateValidatorPointBackward.before(todayMillis + 1L))
                .build();
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.expense_sheet_date_picker_title)
                .setSelection(selected)
                .setCalendarConstraints(constraints)
                .build();
        listenTo(picker);
        picker.show(getChildFragmentManager(), PICKER_TAG);
    }

    private void listenTo(@NonNull MaterialDatePicker<Long> picker) {
        picker.addOnPositiveButtonClickListener(selection -> {
            date = Instant.ofEpochMilli(selection).atZone(ZoneOffset.UTC).toLocalDate();
            showDate();
            refreshGuard();
        });
    }

    /** After a rotation the framework restores the open picker but not its listener. */
    @SuppressWarnings("unchecked")
    private void reattachPickerListener() {
        Fragment restored = getChildFragmentManager().findFragmentByTag(PICKER_TAG);
        if (restored instanceof MaterialDatePicker) {
            listenTo((MaterialDatePicker<Long>) restored);
        }
    }

    private void submit() {
        binding.expenseSheetError.setVisibility(View.GONE);
        Set<ExpenseFormError> errors = viewModel.save(editingId, date,
                ExpenseCategoryChips.selected(binding.expenseSheetCategories),
                binding.expenseSheetAmount.getCentavosOrNull(), textOf(binding.expenseSheetNoteInput));
        showErrors(errors);
    }

    private void showErrors(@NonNull Set<ExpenseFormError> errors) {
        binding.expenseSheetAmount.setErrorText(firstOf(errors, ExpenseFormError.AMOUNT_REQUIRED,
                ExpenseFormError.AMOUNT_TOO_LARGE));
        binding.expenseSheetDateLayout.setError(firstOf(errors, ExpenseFormError.DATE_IN_FUTURE));
        binding.expenseSheetNoteLayout.setError(firstOf(errors, ExpenseFormError.NOTE_REQUIRED,
                ExpenseFormError.NOTE_TOO_LONG));
        String category = firstOf(errors, ExpenseFormError.CATEGORY_REQUIRED);
        binding.expenseSheetCategoryError.setText(category);
        binding.expenseSheetCategoryError.setVisibility(category == null ? View.GONE : View.VISIBLE);
    }

    @Nullable
    private String firstOf(@NonNull Set<ExpenseFormError> errors, @NonNull ExpenseFormError... candidates) {
        for (ExpenseFormError candidate : candidates) {
            if (errors.contains(candidate)) {
                return getString(ExpenseTexts.error(candidate));
            }
        }
        return null;
    }

    private void askDelete() {
        String id = editingId;
        if (id == null) {
            return;
        }
        ConfirmDialog.with(requireContext())
                .action(R.string.expense_confirm_action_delete)
                .message(R.string.expense_confirm_delete_message)
                .confirmLabel(R.string.action_delete)
                .destructive(true)
                .onConfirm(() -> viewModel.delete(id))
                .show();
    }

    private void observeViewModel() {
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.expenseSheetSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.expenseSheetSave.setEnabled(!saving);
            binding.expenseSheetDelete.setEnabled(!saving);
        });
        viewModel.getCloseSheet().observe(getViewLifecycleOwner(), event -> {
            if (event != null && event.consume() != null) {
                dismiss();
            }
        });
        viewModel.getFailures().observe(getViewLifecycleOwner(), event -> {
            ExpenseMessage message = event == null ? null : event.consume();
            if (message != null) {
                binding.expenseSheetError.setText(ExpenseTexts.message(message));
                binding.expenseSheetError.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
