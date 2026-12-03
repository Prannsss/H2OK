package com.h2ok.prannsss.app.ui.buyer.orders;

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
import com.h2ok.prannsss.app.ui.buyer.BuyerNavigator;
import com.h2ok.prannsss.app.databinding.FragmentBuyerOrdersBinding;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Orders tab: "In progress" and "Past" orders. A tap opens the tracking screen; Reorder is a hook
 * that only shows a message until the ordering flow is connected, see {@link #openReorder}.
 */
@AndroidEntryPoint
public class OrdersFragment extends Fragment implements OrdersScreen.Host {

    private FragmentBuyerOrdersBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forTab(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentBuyerOrdersBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        OrdersViewModel viewModel = new ViewModelProvider(this).get(OrdersViewModel.class);
        OrdersScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void openTracking(@NonNull String orderId) {
        Bundle args = new Bundle();
        args.putString(OrderTrackingViewModel.ARG_ORDER_ID, orderId);
        NavHostFragment.findNavController(this).navigate(R.id.actionBuyerOrdersToTracking, args);
    }

    /** Starts a new order pre-filled from a past order, at today's prices. */
    @Override
    public void openReorder(@NonNull String orderId) {
        BuyerNavigator.openNewOrder(this, orderId);
    }
}
