package com.h2ok.prannsss.app.ui.owner.inventory;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.databinding.FragmentInventoryItemBinding;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/** Inventory item detail: on-hand amount, stock in and adjust, products that use it, history. */
@AndroidEntryPoint
public class InventoryItemFragment extends Fragment implements InventoryItemScreen.Host {

    private FragmentInventoryItemBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentInventoryItemBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        InventoryItemViewModel viewModel =
                new ViewModelProvider(this).get(InventoryItemViewModel.class);
        binding.inventoryItemToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        InventoryItemScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void showMessage(@StringRes int messageRes) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), messageRes, Snackbar.LENGTH_SHORT).show();
        }
    }

    @Override
    public void openStockIn() {
        if (getChildFragmentManager().findFragmentByTag(StockInSheet.TAG) == null) {
            new StockInSheet().show(getChildFragmentManager(), StockInSheet.TAG);
        }
    }

    @Override
    public void openAdjust() {
        if (getChildFragmentManager().findFragmentByTag(AdjustSheet.TAG) == null) {
            new AdjustSheet().show(getChildFragmentManager(), AdjustSheet.TAG);
        }
    }
}
