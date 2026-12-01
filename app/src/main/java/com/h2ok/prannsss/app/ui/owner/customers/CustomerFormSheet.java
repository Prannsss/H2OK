package com.h2ok.prannsss.app.ui.owner.customers;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetCustomerFormBinding;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

import dagger.hilt.android.AndroidEntryPoint;

import java.util.Set;

/**
 * Bottom sheet to add a customer, or, when given a customer id, to edit one. Names are saved in
 * Title Case, text has its spacing cleaned and the mobile number is saved as +639...
 */
@AndroidEntryPoint
public class CustomerFormSheet extends BaseCustomerSheet {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "CustomerFormSheet";

    private SheetCustomerFormBinding binding;
    private CustomerFormViewModel viewModel;
    @Nullable
    private DirtyTracker tracker;
    private boolean limitFilled;
    private boolean restored;

    /**
     * Creates a sheet that edits an existing customer.
     *
     * @param customerId the id of the customer, required
     * @return the sheet, ready to show
     */
    @NonNull
    public static CustomerFormSheet forCustomer(@NonNull String customerId) {
        CustomerFormSheet sheet = new CustomerFormSheet();
        Bundle args = new Bundle();
        args.putString(CustomerFormViewModel.ARG_CUSTOMER_ID, customerId);
        sheet.setArguments(args);
        return sheet;
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetCustomerFormBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(CustomerFormViewModel.class);
        restored = savedInstanceState != null;
        binding.customerFormTitle.setText(viewModel.isEditing() ? R.string.customers_form_title_edit
                : R.string.customers_form_title_add);
        binding.customerFormLimit.setVisibility(View.VISIBLE);
        binding.customerFormCreditSwitch.setOnCheckedChangeListener((button, checked) -> {
            binding.customerFormLimit.setVisibility(checked ? View.VISIBLE : View.GONE);
            refreshGuard();
        });
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                refreshGuard();
            }
        };
        binding.customerFormNameInput.addTextChangedListener(watcher);
        binding.customerFormAddressInput.addTextChangedListener(watcher);
        binding.customerFormLandmarkInput.addTextChangedListener(watcher);
        binding.customerFormMobile.setOnValidityChangedListener(valid -> refreshGuard());
        binding.customerFormLimit.setOnAmountChangedListener(amount -> refreshGuard());
        guardUnsavedChanges(this::isDirty);
        binding.customerFormCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.customerFormSave.setOnClickListener(v -> onSaveClicked());
        observeViewModel();
    }

    private boolean isDirty() {
        return tracker != null && tracker.isDirty(currentValues());
    }

    private String[] currentValues() {
        return new String[] {
            textOf(binding.customerFormNameInput),
            binding.customerFormMobile.getDigits(),
            textOf(binding.customerFormAddressInput),
            textOf(binding.customerFormLandmarkInput),
            String.valueOf(binding.customerFormCreditSwitch.isChecked()),
            String.valueOf(binding.customerFormLimit.getCentavosOrNull())
        };
    }

    private void startTracking() {
        tracker = DirtyTracker.startingWith(currentValues());
    }

    private void fill(@NonNull Customer customer) {
        binding.customerFormNameInput.setText(customer.getName());
        binding.customerFormMobile.setNumber(customer.getMobile());
        binding.customerFormAddressInput.setText(customer.getAddress());
        binding.customerFormLandmarkInput.setText(customer.getLandmark());
        binding.customerFormCreditSwitch.setChecked(customer.isCreditEnabled());
        binding.customerFormLimit.setCentavos(customer.getCreditLimitCentavos());
        limitFilled = true;
        startTracking();
    }

    private void observeViewModel() {
        if (viewModel.isEditing()) {
            viewModel.getCustomer().observe(getViewLifecycleOwner(), customer -> {
                if (customer != null && tracker == null) {
                    if (restored) {
                        startTracking();
                    } else {
                        fill(customer);
                    }
                }
            });
        } else {
            viewModel.getDefaultLimitCentavos().observe(getViewLifecycleOwner(), limit -> {
                if (!limitFilled && limit != null) {
                    if (!restored) {
                        binding.customerFormLimit.setCentavos(limit);
                    }
                    limitFilled = true;
                    startTracking();
                }
            });
        }
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.customerFormSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.customerFormSave.setEnabled(!saving);
        });
        viewModel.getFailures().observe(getViewLifecycleOwner(), event -> {
            CustomerMessage message = event.consume();
            if (message != null) {
                Snackbar.make(binding.getRoot(), CustomerTexts.message(message),
                        Snackbar.LENGTH_LONG).show();
            }
        });
        viewModel.getSaved().observe(getViewLifecycleOwner(), event -> {
            CustomerMessage message = event.consume();
            if (message != null) {
                View parent = requireParentFragment().getView();
                if (parent != null) {
                    Snackbar.make(parent, CustomerTexts.message(message), Snackbar.LENGTH_SHORT).show();
                }
                dismiss();
            }
        });
    }

    /** Turning utang off asks "Are you sure?" first; everything else saves at once. */
    private void onSaveClicked() {
        Customer existing = viewModel.getCustomer().getValue();
        boolean turningOff = viewModel.isEditing() && existing != null && existing.isCreditEnabled()
                && !binding.customerFormCreditSwitch.isChecked();
        if (turningOff) {
            ConfirmDialog.with(requireContext())
                    .action(R.string.customers_confirm_action_utang_off, existing.getName())
                    .message(R.string.customers_confirm_utang_off_message)
                    .confirmLabel(R.string.customers_confirm_turn_off)
                    .destructive(true)
                    .onConfirm(this::submit)
                    .show();
        } else {
            submit();
        }
    }

    private void submit() {
        if (binding == null) {
            return;
        }
        Set<CustomerFormError> errors = viewModel.save(textOf(binding.customerFormNameInput),
                binding.customerFormMobile.getDigits(), textOf(binding.customerFormAddressInput),
                textOf(binding.customerFormLandmarkInput), binding.customerFormCreditSwitch.isChecked(),
                binding.customerFormLimit.getCentavosOrNull());
        binding.customerFormNameLayout.setError(errorText(errors, CustomerFormError.NAME_REQUIRED,
                CustomerFormError.NAME_TOO_LONG));
        binding.customerFormMobile.setErrorText(errorText(errors, CustomerFormError.MOBILE_INVALID));
        binding.customerFormAddressLayout.setError(errorText(errors, CustomerFormError.ADDRESS_TOO_LONG));
        binding.customerFormLandmarkLayout.setError(errorText(errors, CustomerFormError.LANDMARK_TOO_LONG));
        binding.customerFormLimit.setErrorText(errorText(errors, CustomerFormError.LIMIT_REQUIRED));
    }

    @Nullable
    private String errorText(@NonNull Set<CustomerFormError> errors, @NonNull CustomerFormError... kinds) {
        for (CustomerFormError kind : kinds) {
            if (errors.contains(kind)) {
                return getString(CustomerTexts.formError(kind));
            }
        }
        return null;
    }

    @Override
    public void onDestroyView() {
        binding = null;
        tracker = null;
        limitFilled = false;
        super.onDestroyView();
    }
}
