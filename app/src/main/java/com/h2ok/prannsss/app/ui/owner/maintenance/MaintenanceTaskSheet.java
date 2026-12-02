package com.h2ok.prannsss.app.ui.owner.maintenance;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetMaintenanceTaskBinding;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;
import com.h2ok.prannsss.app.ui.components.GuardedSheetFragment;

import java.time.LocalDate;
import java.util.Set;

/**
 * Bottom sheet to add or edit a maintenance task: name, interval in days and a note. Saving needs no
 * confirmation; delete and discarding unsaved edits ask "Are you sure?".
 */
public class MaintenanceTaskSheet extends GuardedSheetFragment {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "MaintenanceTaskSheet";
    /** Argument that holds the id of the task to edit; missing when adding. */
    public static final String ARG_TASK_ID = "taskId";

    private SheetMaintenanceTaskBinding binding;
    private MaintenanceViewModel viewModel;
    @Nullable
    private String editingId;

    /**
     * Creates the sheet.
     *
     * @param taskId the task to edit, null to add a new one
     * @return the sheet
     */
    @NonNull
    public static MaintenanceTaskSheet newInstance(@Nullable String taskId) {
        MaintenanceTaskSheet sheet = new MaintenanceTaskSheet();
        if (taskId != null) {
            Bundle args = new Bundle();
            args.putString(ARG_TASK_ID, taskId);
            sheet.setArguments(args);
        }
        return sheet;
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetMaintenanceTaskBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireParentFragment()).get(MaintenanceViewModel.class);
        viewModel.sheetOpened();
        editingId = getArguments() == null ? null : getArguments().getString(ARG_TASK_ID);
        MaintenanceTask existing = editingId == null ? null : viewModel.findTask(editingId);
        if (savedInstanceState == null && existing != null) {
            binding.maintenanceSheetNameInput.setText(existing.getName());
            binding.maintenanceSheetIntervalInput.setText(String.valueOf(existing.getIntervalDays()));
            binding.maintenanceSheetNoteInput.setText(existing.getNote());
        }
        boolean editing = existing != null;
        binding.maintenanceSheetTitle.setText(editing ? R.string.maintenance_sheet_title_edit
                : R.string.maintenance_sheet_title_add);
        binding.maintenanceSheetDelete.setVisibility(editing ? View.VISIBLE : View.GONE);
        refreshHelper();
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // Only the change matters.
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                binding.maintenanceSheetNameLayout.setError(null);
                binding.maintenanceSheetIntervalLayout.setError(null);
                binding.maintenanceSheetNoteLayout.setError(null);
                refreshHelper();
                refreshGuard();
            }

            @Override
            public void afterTextChanged(Editable s) {
                // Only the change matters.
            }
        };
        binding.maintenanceSheetNameInput.addTextChangedListener(watcher);
        binding.maintenanceSheetIntervalInput.addTextChangedListener(watcher);
        binding.maintenanceSheetNoteInput.addTextChangedListener(watcher);
        guardUnsavedChanges(() -> viewModel.isDirty(editingId, textOf(binding.maintenanceSheetNameInput),
                textOf(binding.maintenanceSheetIntervalInput), textOf(binding.maintenanceSheetNoteInput)));
        binding.maintenanceSheetCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.maintenanceSheetSave.setOnClickListener(v -> submit());
        binding.maintenanceSheetDelete.setOnClickListener(v -> askDelete());
        observeViewModel();
    }

    private void refreshHelper() {
        if (editingId != null) {
            binding.maintenanceSheetIntervalLayout.setHelperText(null);
            return;
        }
        LocalDate first = viewModel.firstDueFor(textOf(binding.maintenanceSheetIntervalInput));
        binding.maintenanceSheetIntervalLayout.setHelperText(first == null ? null
                : getString(R.string.maintenance_sheet_next_due_hint,
                        MaintenanceTexts.date(first, viewModel.today())));
    }

    private void submit() {
        binding.maintenanceSheetError.setVisibility(View.GONE);
        Set<MaintenanceFormError> errors = viewModel.save(editingId, textOf(binding.maintenanceSheetNameInput),
                textOf(binding.maintenanceSheetIntervalInput), textOf(binding.maintenanceSheetNoteInput));
        binding.maintenanceSheetNameLayout.setError(firstOf(errors, MaintenanceFormError.NAME_REQUIRED,
                MaintenanceFormError.NAME_TOO_LONG));
        binding.maintenanceSheetIntervalLayout.setError(firstOf(errors, MaintenanceFormError.INTERVAL_REQUIRED,
                MaintenanceFormError.INTERVAL_OUT_OF_RANGE));
        binding.maintenanceSheetNoteLayout.setError(firstOf(errors, MaintenanceFormError.NOTE_TOO_LONG));
    }

    @Nullable
    private String firstOf(@NonNull Set<MaintenanceFormError> errors, @NonNull MaintenanceFormError... candidates) {
        for (MaintenanceFormError candidate : candidates) {
            if (errors.contains(candidate)) {
                return getString(MaintenanceTexts.error(candidate));
            }
        }
        return null;
    }

    private void askDelete() {
        String id = editingId;
        MaintenanceTask task = id == null ? null : viewModel.findTask(id);
        if (id == null || task == null) {
            return;
        }
        ConfirmDialog.with(requireContext())
                .action(R.string.maintenance_confirm_action_delete)
                .message(R.string.maintenance_confirm_delete_message, task.getName())
                .confirmLabel(R.string.action_delete)
                .destructive(true)
                .onConfirm(() -> viewModel.delete(id))
                .show();
    }

    private void observeViewModel() {
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.maintenanceSheetSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.maintenanceSheetSave.setEnabled(!saving);
            binding.maintenanceSheetDelete.setEnabled(!saving);
        });
        viewModel.getCloseSheet().observe(getViewLifecycleOwner(), event -> {
            if (event != null && event.consume() != null) {
                dismiss();
            }
        });
        viewModel.getFailures().observe(getViewLifecycleOwner(), event -> {
            MaintenanceMessage message = event == null ? null : event.consume();
            if (message != null) {
                binding.maintenanceSheetError.setText(MaintenanceTexts.text(requireContext(),
                        new MaintenanceResult(message, null, null), viewModel.today()));
                binding.maintenanceSheetError.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
