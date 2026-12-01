package com.h2ok.prannsss.app.ui.owner.inventory;

import android.os.Bundle;
import android.text.InputType;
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
import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetInventoryStockInBinding;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Bottom sheet to record stock received: quantity, date, optional cost and note. */
public class StockInSheet extends BaseInventorySheet {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "InventoryStockInSheet";

    private static final String PICKER_TAG = "InventoryStockInDatePicker";
    private static final String STATE_DATE = "date";
    private static final String DATE_PATTERN = "MMM d, yyyy";

    private final DateTimeFormatter dateFormat =
            DateTimeFormatter.ofPattern(DATE_PATTERN, Locale.US);
    private SheetInventoryStockInBinding binding;
    private InventoryItemViewModel viewModel;
    private LocalDate date;
    private QuantityUnit unit = QuantityUnit.PIECES;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetInventoryStockInBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireParentFragment())
                .get(InventoryItemViewModel.class);
        date = savedInstanceState == null
                ? viewModel.today() : LocalDate.ofEpochDay(savedInstanceState.getLong(STATE_DATE));
        InventoryItem item = viewModel.getItem().getValue() == null
                ? null : viewModel.getItem().getValue().getData();
        if (item != null) {
            unit = item.getUnit();
        }
        binding.inventoryStockInQtyLayout.setHint(
                getString(R.string.inventory_stock_in_quantity_label, unit.getSymbol()));
        binding.inventoryStockInQtyInput.setInputType(unit == QuantityUnit.LITERS
                ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                : InputType.TYPE_CLASS_NUMBER);
        showDate();
        binding.inventoryStockInDateInput.setOnClickListener(v -> pickDate());
        binding.inventoryStockInDateLayout.setEndIconOnClickListener(v -> pickDate());
        DirtyTracker tracker = DirtyTracker.startingWith("", viewModel.today().toString(), "", "");
        guardUnsavedChanges(() -> tracker.isDirty(textOf(binding.inventoryStockInQtyInput),
                date.toString(), textOf(binding.inventoryStockInCostLayout.getEditText()),
                textOf(binding.inventoryStockInNoteInput)));
        binding.inventoryStockInCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.inventoryStockInSave.setOnClickListener(v -> submit());
        reattachPickerListener();
        observeViewModel();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_DATE, date.toEpochDay());
    }

    private void showDate() {
        String text = dateFormat.format(date);
        binding.inventoryStockInDateInput.setText(date.equals(viewModel.today())
                ? getString(R.string.inventory_stock_in_date_today, text) : text);
        binding.inventoryStockInDateLayout.setError(null);
    }

    private void pickDate() {
        long todayMillis = viewModel.today().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        CalendarConstraints constraints = new CalendarConstraints.Builder()
                .setEnd(todayMillis)
                .setOpenAt(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
                .setValidator(DateValidatorPointBackward.before(todayMillis + 1L))
                .build();
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.inventory_stock_in_date_picker_title)
                .setSelection(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
                .setCalendarConstraints(constraints)
                .build();
        listenTo(picker);
        picker.show(getChildFragmentManager(), PICKER_TAG);
    }

    private void listenTo(@NonNull MaterialDatePicker<Long> picker) {
        picker.addOnPositiveButtonClickListener(selection -> {
            date = Instant.ofEpochMilli(selection).atZone(ZoneOffset.UTC).toLocalDate();
            showDate();
        });
    }

    /** After a rotation the framework restores the open picker but not its listener. */
    @SuppressWarnings("unchecked")
    private void reattachPickerListener() {
        Fragment restored =
                getChildFragmentManager().findFragmentByTag(PICKER_TAG);
        if (restored instanceof MaterialDatePicker) {
            listenTo((MaterialDatePicker<Long>) restored);
        }
    }

    private void submit() {
        FormErrors errors = viewModel.stockIn(textOf(binding.inventoryStockInQtyInput), date,
                textOf(binding.inventoryStockInCostLayout.getEditText()), textOf(binding.inventoryStockInNoteInput));
        binding.inventoryStockInQtyLayout.setError(quantityError(errors));
        binding.inventoryStockInDateLayout.setError(dateError(errors));
        binding.inventoryStockInCostLayout.setError(errors.has(InventoryInputError.COST_INVALID)
                ? text(InventoryInputError.COST_INVALID) : null);
        binding.inventoryStockInNoteLayout.setError(errors.has(InventoryInputError.NOTE_TOO_LONG)
                ? text(InventoryInputError.NOTE_TOO_LONG) : null);
    }

    @Nullable
    private String dateError(@NonNull FormErrors errors) {
        if (errors.has(InventoryInputError.DATE_IN_FUTURE)) {
            return text(InventoryInputError.DATE_IN_FUTURE);
        }
        if (errors.has(InventoryInputError.DATE_MISSING)) {
            return text(InventoryInputError.DATE_MISSING);
        }
        return null;
    }

    @Nullable
    private String quantityError(@NonNull FormErrors errors) {
        if (errors.has(InventoryInputError.QUANTITY_INVALID)) {
            return text(InventoryInputError.QUANTITY_INVALID);
        }
        if (errors.has(InventoryInputError.QUANTITY_NOT_POSITIVE)) {
            return text(InventoryInputError.QUANTITY_NOT_POSITIVE);
        }
        return null;
    }

    private String text(InventoryInputError error) {
        return getString(InventoryTexts.inputError(error, unit));
    }

    private void observeViewModel() {
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.inventoryStockInSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.inventoryStockInSave.setEnabled(!saving);
        });
        viewModel.getSaved().observe(getViewLifecycleOwner(), event -> {
            if (event.consume() != null) {
                dismiss();
            }
        });
        viewModel.getFormFailures().observe(getViewLifecycleOwner(), event -> {
            InventoryMessage message = event.consume();
            if (message != null) {
                Snackbar.make(binding.getRoot(), InventoryTexts.message(message),
                        Snackbar.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
