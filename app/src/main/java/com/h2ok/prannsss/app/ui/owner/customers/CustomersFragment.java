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
import com.h2ok.prannsss.app.databinding.FragmentOwnerCustomersBinding;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;

import dagger.hilt.android.AndroidEntryPoint;

/** The Customers tab: search, filter chips, the utang total card, the list and Add customer. */
@AndroidEntryPoint
public class CustomersFragment extends Fragment implements CustomersScreen.Host {

    private FragmentOwnerCustomersBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forTab(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentOwnerCustomersBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        CustomersViewModel viewModel = new ViewModelProvider(this).get(CustomersViewModel.class);
        ScreenVisibility.bind(getViewLifecycleOwner(), viewModel);
        CustomersScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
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
        NavHostFragment.findNavController(this).navigate(R.id.actionOwnerCustomersToProfile, args);
    }

    @Override
    public void openUtangLedger() {
        NavHostFragment.findNavController(this).navigate(R.id.actionOwnerCustomersToUtangLedger);
    }

    @Override
    public void openAddCustomer() {
        if (getChildFragmentManager().findFragmentByTag(CustomerFormSheet.TAG) == null) {
            new CustomerFormSheet().show(getChildFragmentManager(), CustomerFormSheet.TAG);
        }
    }
}
