package com.h2ok.prannsss.app.ui.owner;

import android.content.Intent;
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
import com.h2ok.prannsss.app.databinding.FragmentOwnerMoreBinding;
import com.h2ok.prannsss.app.ui.LauncherActivity;

import dagger.hilt.android.AndroidEntryPoint;

/** The More tab: station details and sign out. */
@AndroidEntryPoint
public class MoreFragment extends Fragment {

    private FragmentOwnerMoreBinding binding;
    private MoreViewModel viewModel;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentOwnerMoreBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(MoreViewModel.class);
        binding.ownerMoreStationRow.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.actionOwnerMoreToStationDetails));
        binding.ownerMoreSignOutRow.setOnClickListener(v -> confirmSignOut());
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
        Intent intent = new Intent(requireContext(), LauncherActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}
