package com.h2ok.prannsss.app.ui.owner.orders;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetVoidSaleBinding;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

import dagger.hilt.android.AndroidEntryPoint;

import java.util.Set;

/**
 * Bottom sheet to void a completed app order. It behaves like the sale void sheet of the counter
 * (reason chips, Other needs a note, red "Are you sure?" dialog) and shares its layout, but it
 * works on an order of this screen and needs a connection. Stock, utang and borrowed gallons are
 * put back, and the buyer is told.
 */
@AndroidEntryPoint
public class OrderVoidSheet extends OrderBottomSheet {

    private SheetVoidSaleBinding binding;
    private OrderFormViewModel viewModel;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetVoidSaleBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(OrderFormViewModel.class);
        binding.voidTitle.setText(R.string.owner_orders_void_title);
        binding.voidConfirm.setText(R.string.owner_orders_void_button);
        viewModel.getOrder().observe(getViewLifecycleOwner(), state -> {
            Order order = state.getData();
            if (order != null) {
                binding.voidSubtitle.setText(getString(R.string.owner_orders_void_subtitle,
                        order.getNumber().getValue()));
            }
        });
        binding.voidReasons.setOnCheckedStateChangeListener((group, ids) -> {
            refreshNoteHint();
            refreshGuard();
        });
        binding.voidNoteInput.addTextChangedListener(new TextChangeListener(text -> refreshGuard()));
        DirtyTracker tracker = DirtyTracker.startingWith("", String.valueOf((Object) null));
        guardUnsavedChanges(() -> tracker.isDirty(noteText(), String.valueOf(selectedReason())));
        binding.voidCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.voidConfirm.setOnClickListener(v -> onVoidClicked());
        refreshNoteHint();
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.voidSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.voidConfirm.setEnabled(!saving);
        });
        viewModel.getOutcomes().observe(getViewLifecycleOwner(), event -> {
            OrderNotice notice = event.consume();
            if (notice != null) {
                deliver(notice, binding.getRoot());
            }
        });
    }

    @Nullable
    private VoidReason selectedReason() {
        int id = binding.voidReasons.getCheckedChipId();
        if (id == R.id.voidReasonWrongItem) {
            return VoidReason.WRONG_ITEM;
        }
        if (id == R.id.voidReasonWrongAmount) {
            return VoidReason.WRONG_AMOUNT;
        }
        if (id == R.id.voidReasonCustomerReturned) {
            return VoidReason.CUSTOMER_RETURNED;
        }
        if (id == R.id.voidReasonOther) {
            return VoidReason.OTHER;
        }
        return null;
    }

    private String noteText() {
        return binding.voidNoteInput.getText() == null
                ? "" : binding.voidNoteInput.getText().toString();
    }

    private void refreshNoteHint() {
        VoidReason reason = selectedReason();
        binding.voidNoteLayout.setHint(getString(reason != null && reason.requiresNote()
                ? R.string.sales_void_note_required : R.string.sales_void_note_optional));
        binding.voidReasonError.setVisibility(View.GONE);
        binding.voidNoteLayout.setError(null);
    }

    /** Checks the form, then asks "Are you sure you want to void ...?" before saving. */
    private void onVoidClicked() {
        Set<FormError> errors = viewModel.validateVoid(selectedReason(), noteText());
        showErrors(errors);
        UiState<Order> state = viewModel.getOrder().getValue();
        Order order = state == null ? null : state.getData();
        if (order != null && errors.contains(FormError.NOT_ALLOWED)) {
            deliver(OrderNotice.of(OrderNotice.Kind.STALE, order.getNumber().getValue()),
                    binding.getRoot());
            return;
        }
        if (!errors.isEmpty() || order == null) {
            return;
        }
        ConfirmDialog.with(requireContext())
                .action(R.string.sales_void_confirm_action, order.getNumber().getValue())
                .message(R.string.owner_orders_void_confirm_message)
                .confirmLabel(R.string.owner_orders_void_button)
                .destructive(true)
                .onConfirm(() -> {
                    if (binding != null) {
                        showErrors(viewModel.voidOrder(selectedReason(), noteText()));
                    }
                })
                .show();
    }

    private void showErrors(Set<FormError> errors) {
        binding.voidReasonError.setVisibility(
                errors.contains(FormError.REASON_REQUIRED) ? View.VISIBLE : View.GONE);
        String noteError = null;
        if (errors.contains(FormError.NOTE_REQUIRED)) {
            noteError = getString(R.string.sales_void_error_note_required);
        } else if (errors.contains(FormError.NOTE_TOO_LONG)) {
            noteError = getString(R.string.sales_void_error_note_too_long);
        }
        binding.voidNoteLayout.setError(noteError);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
