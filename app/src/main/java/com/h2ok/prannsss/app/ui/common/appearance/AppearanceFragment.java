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
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * The Appearance screen shared by the owner and buyer shells: theme (System, Light, Dark, and Dynamic
 * color on Android 12 and later), navigation style and whether the item names are shown. Changes are saved at once and the shell's bar updates live.
 */
@AndroidEntryPoint
public class AppearanceFragment extends Fragment {

    private FragmentAppearanceBinding binding;
    private AppearanceViewModel viewModel;
    private ThemeViewModel themeViewModel;
    private boolean rendering;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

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
        themeViewModel = new ViewModelProvider(this).get(ThemeViewModel.class);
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
        bindTheme();
    }

    private void bindTheme() {
        binding.appearanceThemeGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked && !rendering) {
                themeViewModel.selectMode(modeOf(checkedId));
            }
        });
        boolean dynamicAvailable = themeViewModel.isDynamicColorAvailable();
        binding.appearanceDynamicRow.setVisibility(dynamicAvailable ? View.VISIBLE : View.GONE);
        binding.appearanceDynamicColor.setOnCheckedChangeListener((button, checked) -> {
            // Screens created from now on use the new colors; recreating this one shows them at once.
            if (!rendering && themeViewModel.setDynamicColor(checked)) {
                requireActivity().recreate();
            }
        });
        binding.appearanceDynamicRow.setOnClickListener(
                v -> binding.appearanceDynamicColor.toggle());
        themeViewModel.getSettings().observe(getViewLifecycleOwner(), this::renderTheme);
    }

    private static ThemeMode modeOf(int buttonId) {
        if (buttonId == R.id.appearanceThemeLight) {
            return ThemeMode.LIGHT;
        }
        return buttonId == R.id.appearanceThemeDark ? ThemeMode.DARK : ThemeMode.SYSTEM;
    }

    private static int buttonOf(ThemeMode mode) {
        switch (mode) {
            case LIGHT:
                return R.id.appearanceThemeLight;
            case DARK:
                return R.id.appearanceThemeDark;
            case SYSTEM:
            default:
                return R.id.appearanceThemeSystem;
        }
    }

    private void renderTheme(ThemeSettings settings) {
        rendering = true;
        binding.appearanceThemeGroup.check(buttonOf(settings.getMode()));
        binding.appearanceDynamicColor.setChecked(settings.isDynamicColor());
        rendering = false;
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
