package com.h2ok.prannsss.app.ui.owner.orders;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetDeclineOrderBinding;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

import dagger.hilt.android.AndroidEntryPoint;

import java.util.Set;

/**
 * Bottom sheet to decline a PENDING order: choose a reason (Other needs a note), then confirm in a
 * red "Are you sure?" dialog. The buyer sees the reason.
 */
@AndroidEntryPoint
public class DeclineSheet extends OrderBottomSheet {

    private SheetDeclineOrderBinding binding;
    private OrderFormViewModel viewModel;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetDeclineOrderBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(OrderFormViewModel.class);
        viewModel.getOrder().observe(getViewLifecycleOwner(), state -> {
            Order order = state.getData();
            if (order != null) {
                binding.declineSubtitle.setText(getString(R.string.owner_orders_decline_subtitle,
                        order.getNumber().getValue()));
            }
        });
        binding.declineReasons.setOnCheckedStateChangeListener((group, ids) -> {
            refreshNoteHint();
            refreshGuard();
        });
        binding.declineNoteInput.addTextChangedListener(new TextChangeListener(text -> refreshGuard()));
        DirtyTracker tracker = DirtyTracker.startingWith("", String.valueOf((Object) null));
        guardUnsavedChanges(() -> tracker.isDirty(noteText(), String.valueOf(selectedReason())));
        binding.declineCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.declineConfirm.setOnClickListener(v -> onDeclineClicked());
        refreshNoteHint();
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.declineSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.declineConfirm.setEnabled(!saving);
        });
        viewModel.getOutcomes().observe(getViewLifecycleOwner(), event -> {
            OrderNotice notice = event.consume();
            if (notice != null) {
                deliver(notice, binding.getRoot());
            }
        });
    }

    @Nullable
    private DeclineReason selectedReason() {
        int id = binding.declineReasons.getCheckedChipId();
        if (id == R.id.declineReasonOutOfStock) {
            return DeclineReason.OUT_OF_STOCK;
        }
        if (id == R.id.declineReasonNoRider) {
            return DeclineReason.NO_RIDER;
        }
        if (id == R.id.declineReasonOutsideArea) {
            return DeclineReason.OUTSIDE_AREA;
        }
        if (id == R.id.declineReasonClosed) {
            return DeclineReason.STATION_CLOSED;
        }
        if (id == R.id.declineReasonOther) {
            return DeclineReason.OTHER;
        }
        return null;
    }

    private String noteText() {
        return binding.declineNoteInput.getText() == null
                ? "" : binding.declineNoteInput.getText().toString();
    }

    private void refreshNoteHint() {
        DeclineReason reason = selectedReason();
        binding.declineNoteLayout.setHint(getString(reason != null && reason.requiresNote()
                ? R.string.owner_orders_note_required : R.string.owner_orders_note_optional));
        binding.declineReasonError.setVisibility(View.GONE);
        binding.declineNoteLayout.setError(null);
    }

    /** Checks the form, then asks "Are you sure you want to decline ...?" before saving. */
    private void onDeclineClicked() {
        Set<FormError> errors = viewModel.validateDecline(selectedReason(), noteText());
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
                .action(R.string.owner_orders_confirm_decline_action, order.getNumber().getValue())
                .message(R.string.owner_orders_confirm_decline_message)
                .confirmLabel(R.string.owner_orders_decline_button)
                .destructive(true)
                .onConfirm(() -> {
                    if (binding != null) {
                        showErrors(viewModel.decline(selectedReason(), noteText()));
                    }
                })
                .show();
    }

    private void showErrors(Set<FormError> errors) {
        binding.declineReasonError.setVisibility(
                errors.contains(FormError.REASON_REQUIRED) ? View.VISIBLE : View.GONE);
        String noteError = null;
        if (errors.contains(FormError.NOTE_REQUIRED)) {
            noteError = getString(R.string.owner_orders_error_note_required);
        } else if (errors.contains(FormError.NOTE_TOO_LONG)) {
            noteError = getString(R.string.owner_orders_error_note_too_long);
        }
        binding.declineNoteLayout.setError(noteError);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
