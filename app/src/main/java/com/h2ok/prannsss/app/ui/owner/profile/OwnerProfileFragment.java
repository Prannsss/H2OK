package com.h2ok.prannsss.app.ui.owner.profile;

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
import com.h2ok.prannsss.app.databinding.FragmentOwnerProfileBinding;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/** The owner Profile screen: edit name and mobile, see email and role. Only renders state. */
@AndroidEntryPoint
public class OwnerProfileFragment extends Fragment implements OwnerProfileScreen.Host {

    private FragmentOwnerProfileBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentOwnerProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        OwnerProfileViewModel viewModel =
                new ViewModelProvider(this).get(OwnerProfileViewModel.class);
        binding.ownerProfileToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        OwnerProfileScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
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
}
