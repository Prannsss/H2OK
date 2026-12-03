package com.h2ok.prannsss.app.ui.owner.catalog;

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
import com.h2ok.prannsss.app.databinding.FragmentCatalogBinding;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Catalog &amp; prices: tabs for container sizes, water types, the price grid, add-ons and fees.
 * Shows the edit sheets and opens the recipe editor.
 */
@AndroidEntryPoint
public class CatalogFragment extends Fragment
        implements CatalogScreen.Host, CatalogSheet.Host {

    private FragmentCatalogBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentCatalogBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        CatalogViewModel viewModel = new ViewModelProvider(this).get(CatalogViewModel.class);
        FeesViewModel feesViewModel = new ViewModelProvider(this).get(FeesViewModel.class);
        binding.catalogToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        CatalogScreen.bind(binding, viewModel, feesViewModel, getViewLifecycleOwner(), this);
        getParentFragmentManager().setFragmentResultListener(RecipeEditorFragment.RESULT_SAVED,
                getViewLifecycleOwner(), (key, result) -> showMessage(R.string.catalog_saved));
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
    public void editSize(@Nullable String sizeId) {
        SizeEditSheet.newInstance(sizeId).show(getChildFragmentManager(), SizeEditSheet.TAG);
    }

    @Override
    public void editWaterType(@Nullable String typeId) {
        WaterTypeEditSheet.newInstance(typeId)
                .show(getChildFragmentManager(), WaterTypeEditSheet.TAG);
    }

    @Override
    public void editAddon(@Nullable String addonId) {
        AddonEditSheet.newInstance(addonId).show(getChildFragmentManager(), AddonEditSheet.TAG);
    }

    @Override
    public void editPrice(@NonNull String sizeId, @NonNull String typeId) {
        PriceCellSheet.newInstance(sizeId, typeId)
                .show(getChildFragmentManager(), PriceCellSheet.TAG);
    }

    @Override
    public void openRecipe(@NonNull RecipeTargetKind kind, @NonNull String primaryId,
            @Nullable String secondaryId) {
        NavHostFragment.findNavController(this).navigate(R.id.actionCatalogToRecipeEditor,
                RecipeEditorFragment.args(kind, primaryId, secondaryId));
    }
}
