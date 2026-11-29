package com.h2ok.prannsss.app.ui.common.appearance;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentAppearanceBinding;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * The Appearance screen shared by the owner and buyer shells: navigation style and whether the
 * item names are shown. Changes are saved at once and the shell's bar updates live.
 */
@AndroidEntryPoint
public class AppearanceFragment extends Fragment {

    private FragmentAppearanceBinding binding;
    private AppearanceViewModel viewModel;
    private boolean rendering;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentAppearanceBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(AppearanceViewModel.class);
        binding.appearanceToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        binding.appearanceStyleGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked && !rendering) {
                viewModel.selectStyle(checkedId == R.id.appearanceStyleFloat
                        ? NavigationStyle.FLOAT : NavigationStyle.COMPACT);
            }
        });
        binding.appearanceShowLabels.setOnCheckedChangeListener((button, checked) -> {
            if (!rendering) {
                viewModel.setShowLabels(checked);
            }
        });
        binding.appearanceLabelsRow.setOnClickListener(
                v -> binding.appearanceShowLabels.toggle());
        viewModel.getAppearance().observe(getViewLifecycleOwner(), this::render);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void render(NavigationAppearance appearance) {
        rendering = true;
        binding.appearanceStyleGroup.check(appearance.getStyle() == NavigationStyle.FLOAT
                ? R.id.appearanceStyleFloat : R.id.appearanceStyleCompact);
        binding.appearanceShowLabels.setChecked(appearance.isShowLabels());
        binding.appearancePreview.setAppearance(appearance);
        rendering = false;
    }
}
