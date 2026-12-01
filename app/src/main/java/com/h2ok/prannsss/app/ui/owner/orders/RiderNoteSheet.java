package com.h2ok.prannsss.app.ui.owner.orders;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetRiderNoteBinding;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.AndroidEntryPoint;

import java.util.Set;

/**
 * Bottom sheet for the rider note the buyer sees ("Kuya Jun, blue motorbike"). It has two uses:
 * right before a delivery order goes out, where the note is optional and "Skip" sends the order
 * without one; and later, to add or change the note while the order is still being delivered.
 */
@AndroidEntryPoint
public class RiderNoteSheet extends OrderBottomSheet {

    /** Fragment argument: true when the sheet opens right before the order goes out for delivery. */
    public static final String ARG_BEFORE_SENDING_OUT = "beforeSendingOut";

    private SheetRiderNoteBinding binding;
    private OrderFormViewModel viewModel;
    private boolean beforeSendingOut;
    private String startNote = "";

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetRiderNoteBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(OrderFormViewModel.class);
        Bundle args = getArguments();
        beforeSendingOut = args != null && args.getBoolean(ARG_BEFORE_SENDING_OUT);
        binding.riderNoteTitle.setText(beforeSendingOut
                ? R.string.owner_orders_rider_title_send : R.string.owner_orders_rider_title_edit);
        binding.riderNotePrimary.setText(beforeSendingOut
                ? R.string.owner_orders_rider_send : R.string.action_save);
        binding.riderNoteSecondary.setText(beforeSendingOut
                ? R.string.owner_orders_rider_skip : R.string.action_cancel);
        viewModel.getOrder().observe(getViewLifecycleOwner(), this::onOrder);
        binding.riderNoteInput.addTextChangedListener(new TextChangeListener(text -> {
            binding.riderNoteLayout.setError(null);
            refreshGuard();
        }));
        guardUnsavedChanges(() -> !noteText().trim().equals(startNote.trim()));
        binding.riderNoteSecondary.setOnClickListener(v -> {
            if (beforeSendingOut) {
                showErrors(viewModel.sendOut(null));
            } else {
                closeAskingIfDirty();
            }
        });
        binding.riderNotePrimary.setOnClickListener(v -> save());
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.riderNoteSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.riderNotePrimary.setEnabled(!saving);
            binding.riderNoteSecondary.setEnabled(!saving);
        });
        viewModel.getOutcomes().observe(getViewLifecycleOwner(), event -> {
            OrderNotice notice = event.consume();
            if (notice != null) {
                deliver(notice, binding.getRoot());
            }
        });
    }

    private void onOrder(UiState<Order> state) {
        Order order = state.getData();
        if (order == null) {
            return;
        }
        binding.riderNoteSubtitle.setText(getString(beforeSendingOut
                ? R.string.owner_orders_rider_subtitle_send
                : R.string.owner_orders_rider_subtitle_edit, order.getNumber().getValue()));
        if (!beforeSendingOut && startNote.isEmpty() && noteText().isEmpty()
                && order.getRiderNote() != null) {
            startNote = order.getRiderNote();
            binding.riderNoteInput.setText(startNote);
            binding.riderNoteInput.setSelection(startNote.length());
        }
    }

    private String noteText() {
        return binding.riderNoteInput.getText() == null
                ? "" : binding.riderNoteInput.getText().toString();
    }

    private void save() {
        showErrors(beforeSendingOut ? viewModel.sendOut(noteText())
                : viewModel.saveRiderNote(noteText()));
    }

    private void showErrors(Set<FormError> errors) {
        if (errors.contains(FormError.NOTE_TOO_LONG)) {
            binding.riderNoteLayout.setError(getString(R.string.owner_orders_error_rider_too_long));
        }
        UiState<Order> state = viewModel.getOrder().getValue();
        Order order = state == null ? null : state.getData();
        if (order != null && errors.contains(FormError.NOT_ALLOWED)) {
            deliver(OrderNotice.of(OrderNotice.Kind.STALE, order.getNumber().getValue()),
                    binding.getRoot());
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
