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
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentInventoryListBinding;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;

import dagger.hilt.android.AndroidEntryPoint;

/** Inventory list: low-stock banner, last stock-in line, item cards and the Add item button. */
@AndroidEntryPoint
public class InventoryListFragment extends Fragment implements InventoryListScreen.Host {

    private FragmentInventoryListBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentInventoryListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        InventoryListViewModel viewModel =
                new ViewModelProvider(this).get(InventoryListViewModel.class);
        ScreenVisibility.bind(getViewLifecycleOwner(), viewModel);
        binding.inventoryListToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        InventoryListScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void showMessage(@StringRes int messageRes) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), messageRes, Snackbar.LENGTH_SHORT)
                    .setAnchorView(binding.inventoryAddFab).show();
        }
    }

    @Override
    public void openItem(@NonNull InventoryItem item) {
        Bundle args = new Bundle();
        args.putString(InventoryItemViewModel.ARG_ITEM_ID, item.getId());
        NavHostFragment.findNavController(this).navigate(R.id.actionInventoryListToItem, args);
    }

    @Override
    public void openAddItem() {
        if (getChildFragmentManager().findFragmentByTag(ItemSheet.TAG) == null) {
            new ItemSheet().show(getChildFragmentManager(), ItemSheet.TAG);
        }
    }
}
