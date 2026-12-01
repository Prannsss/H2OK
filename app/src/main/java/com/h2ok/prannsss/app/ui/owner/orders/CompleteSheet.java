package com.h2ok.prannsss.app.ui.owner.orders;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.h2ok.prannsss.app.databinding.SheetCompleteOrderBinding;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Bottom sheet that completes an order and settles its payment: cash with an optional change
 * helper, utang with the customer's balance and limit, or a demo e-wallet that already paid.
 * Completing asks "Are you sure?" first.
 */
@AndroidEntryPoint
public class CompleteSheet extends OrderBottomSheet implements CompleteScreen.Host {

    private SheetCompleteOrderBinding binding;
    private CompleteViewModel viewModel;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetCompleteOrderBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(CompleteViewModel.class);
        guardUnsavedChanges(viewModel::isDirty);
        CompleteScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
        viewModel.getState().observe(getViewLifecycleOwner(), state -> refreshGuard());
    }

    @Override
    public void requestClose() {
        closeAskingIfDirty();
    }

    @Override
    public void onOutcome(@NonNull OrderNotice notice) {
        if (binding != null) {
            deliver(notice, binding.getRoot());
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
