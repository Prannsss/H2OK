package com.h2ok.prannsss.app.ui.buyer;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetBuyerAddressBinding;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.SheetDiscardGuard;

import dagger.hilt.android.AndroidEntryPoint;

/** Bottom sheet to add a new delivery address or edit an existing one. */
@AndroidEntryPoint
public class AddressSheet extends BottomSheetDialogFragment {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "AddressSheet";

    private static final String ARG_ID = "id";
    private static final String ARG_LINE = "line";
    private static final String ARG_BARANGAY = "barangay";
    private static final String ARG_CITY = "city";
    private static final String ARG_LANDMARK = "landmark";
    private static final String ARG_DEFAULT = "isDefault";

    private SheetBuyerAddressBinding binding;
    private AddressFormViewModel viewModel;
    private SheetDiscardGuard discardGuard;

    /**
     * Creates the sheet.
     *
     * @param address the address to edit, or null to add a new one
     * @return the sheet, not yet shown
     */
    @NonNull
    public static AddressSheet newInstance(@Nullable Address address) {
        AddressSheet sheet = new AddressSheet();
        if (address != null) {
            Bundle args = new Bundle();
            args.putString(ARG_ID, address.getId());
            args.putString(ARG_LINE, address.getLine());
            args.putString(ARG_BARANGAY, address.getBarangay());
            args.putString(ARG_CITY, address.getCity());
            args.putString(ARG_LANDMARK, address.getLandmark());
            args.putBoolean(ARG_DEFAULT, address.isDefault());
            sheet.setArguments(args);
        }
        return sheet;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Dialog dialog = super.onCreateDialog(savedInstanceState);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        return dialog;
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetBuyerAddressBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(AddressFormViewModel.class);
        Bundle args = getArguments();
        boolean editing = args != null && args.containsKey(ARG_ID);
        binding.addressSheetTitle.setText(editing
                ? R.string.buyer_address_sheet_title_edit : R.string.buyer_address_sheet_title_add);
        if (savedInstanceState == null && editing) {
            fillFromArguments(args);
        }
        DirtyTracker tracker = editing
                ? DirtyTracker.startingWith(args.getString(ARG_LINE), args.getString(ARG_BARANGAY),
                        args.getString(ARG_CITY), args.getString(ARG_LANDMARK),
                        String.valueOf(args.getBoolean(ARG_DEFAULT)))
                : DirtyTracker.startingWith("", "", "", "", String.valueOf(false));
        discardGuard = SheetDiscardGuard.attach(this, () -> tracker.isDirty(
                textOf(binding.addressLineInput), textOf(binding.addressBarangayInput),
                textOf(binding.addressCityInput), textOf(binding.addressLandmarkInput),
                String.valueOf(binding.addressDefaultSwitch.isChecked())));
        binding.addressCancel.setOnClickListener(v -> discardGuard.requestClose());
        binding.addressSave.setOnClickListener(v -> submit(editing ? args.getString(ARG_ID) : null));
        observeViewModel();
    }

    private void fillFromArguments(@NonNull Bundle args) {
        binding.addressLineInput.setText(args.getString(ARG_LINE));
        binding.addressBarangayInput.setText(args.getString(ARG_BARANGAY));
        binding.addressCityInput.setText(args.getString(ARG_CITY));
        binding.addressLandmarkInput.setText(args.getString(ARG_LANDMARK));
        boolean wasDefault = args.getBoolean(ARG_DEFAULT);
        binding.addressDefaultSwitch.setChecked(wasDefault);
        // The only default cannot be switched off; make another address the default instead.
        binding.addressDefaultSwitch.setEnabled(!wasDefault);
    }

    private void submit(@Nullable String id) {
        viewModel.save(id, textOf(binding.addressLineInput), textOf(binding.addressBarangayInput),
                textOf(binding.addressCityInput), textOf(binding.addressLandmarkInput),
                binding.addressDefaultSwitch.isChecked());
    }

    @NonNull
    private static String textOf(@NonNull TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }

    private void observeViewModel() {
        viewModel.getErrors().observe(getViewLifecycleOwner(), errors -> {
            binding.addressLineLayout.setError(errors.isLineMissing()
                    ? getString(R.string.buyer_address_error_line) : null);
            binding.addressBarangayLayout.setError(errors.isBarangayMissing()
                    ? getString(R.string.buyer_address_error_barangay) : null);
            binding.addressCityLayout.setError(errors.isCityMissing()
                    ? getString(R.string.buyer_address_error_city) : null);
        });
        viewModel.getSaveState().observe(getViewLifecycleOwner(), this::renderSaveState);
    }

    private void renderSaveState(@NonNull UiState<Address> state) {
        binding.addressSaving.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
        binding.addressSave.setEnabled(!state.isLoading());
        if (state.getStatus() == UiState.Status.SUCCESS) {
            dismiss();
        } else if (state.getError() != null) {
            Snackbar.make(binding.getRoot(), ErrorMessages.messageFor(state.getError()),
                    Snackbar.LENGTH_LONG).show();
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog instanceof BottomSheetDialog) {
            BottomSheetBehavior<?> behavior = ((BottomSheetDialog) dialog).getBehavior();
            behavior.setSkipCollapsed(true);
            behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        }
    }

    @Override
    public void onDestroyView() {
        discardGuard = null;
        binding = null;
        super.onDestroyView();
    }
}
