package com.h2ok.prannsss.app.ui.owner.customers;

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
import com.h2ok.prannsss.app.databinding.FragmentUtangLedgerBinding;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;

import dagger.hilt.android.AndroidEntryPoint;

/** The Utang ledger: who owes, the largest balance first. */
@AndroidEntryPoint
public class UtangLedgerFragment extends Fragment implements UtangLedgerScreen.Host {

    private FragmentUtangLedgerBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentUtangLedgerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        UtangLedgerViewModel viewModel = new ViewModelProvider(this).get(UtangLedgerViewModel.class);
        ScreenVisibility.bind(getViewLifecycleOwner(), viewModel);
        binding.utangLedgerToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        UtangLedgerScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void openProfile(@NonNull String customerId) {
        Bundle args = new Bundle();
        args.putString(CustomerProfileViewModel.ARG_CUSTOMER_ID, customerId);
        NavHostFragment.findNavController(this).navigate(R.id.actionUtangLedgerToProfile, args);
    }
}
