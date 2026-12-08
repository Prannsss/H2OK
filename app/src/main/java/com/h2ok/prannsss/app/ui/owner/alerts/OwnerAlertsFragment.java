package com.h2ok.prannsss.app.ui.owner.alerts;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentOwnerAlertsBinding;
import com.h2ok.prannsss.app.ui.common.SafeNavigation;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrderDetailViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/** The owner's Alerts screen: what needs attention now, with a tap through to each thing. */
@AndroidEntryPoint
public class OwnerAlertsFragment extends Fragment implements OwnerAlertsScreen.Host {

    private FragmentOwnerAlertsBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentOwnerAlertsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        OwnerAlertsViewModel viewModel = new ViewModelProvider(this).get(OwnerAlertsViewModel.class);
        ScreenVisibility.bind(getViewLifecycleOwner(), viewModel);
        binding.alertsToolbar.setNavigationOnClickListener(v -> SafeNavigation.navigateUp(this));
        OwnerAlertsScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void openOrder(@NonNull String orderId) {
        Bundle args = new Bundle();
        args.putString(OwnerOrderDetailViewModel.ARG_ORDER_ID, orderId);
        SafeNavigation.navigate(this, R.id.actionGlobalOwnerOrderDetail, args);
    }

    @Override
    public void openInventory() {
        SafeNavigation.navigate(this, R.id.actionGlobalOwnerInventory);
    }

    @Override
    public void openMaintenance() {
        SafeNavigation.navigate(this, R.id.actionGlobalMaintenance);
    }
}
