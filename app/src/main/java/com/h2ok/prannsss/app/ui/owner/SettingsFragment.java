package com.h2ok.prannsss.app.ui.owner;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentOwnerSettingsBinding;
import com.h2ok.prannsss.app.ui.LauncherActivity;

import dagger.hilt.android.AndroidEntryPoint;

/** The Settings tab: station details, appearance and sign out. */
@AndroidEntryPoint
public class SettingsFragment extends Fragment {

    private FragmentOwnerSettingsBinding binding;
    private SettingsViewModel viewModel;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentOwnerSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(SettingsViewModel.class);
        binding.ownerSettingsStationRow.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.actionOwnerSettingsToStationDetails));
        binding.ownerSettingsAppearanceRow.getRoot().setOnClickListener(
                v -> NavHostFragment.findNavController(this)
                        .navigate(R.id.actionOwnerSettingsToAppearance));
        binding.ownerSettingsSignOutRow.setOnClickListener(v -> confirmSignOut());
        viewModel.getSignedOut().observe(getViewLifecycleOwner(), event -> {
            if (event.consume() != null) {
                openLauncher();
            }
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void confirmSignOut() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.owner_sign_out_confirm_title)
                .setMessage(R.string.owner_sign_out_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_sign_out, (dialog, which) -> viewModel.signOut())
                .show();
    }

    private void openLauncher() {
        startActivity(LauncherActivity.restartIntent(requireContext()));
    }
}
