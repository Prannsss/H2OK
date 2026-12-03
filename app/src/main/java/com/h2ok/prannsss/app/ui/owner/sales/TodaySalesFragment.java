package com.h2ok.prannsss.app.ui.owner.sales;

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
import com.h2ok.prannsss.app.databinding.FragmentTodaySalesBinding;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/** Today's sales: the day's total, the split by payment, and each sale. Tap one for its receipt. */
@AndroidEntryPoint
public class TodaySalesFragment extends Fragment implements TodaySalesScreen.Host {

    private FragmentTodaySalesBinding binding;
    private TodaySalesViewModel viewModel;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentTodaySalesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(TodaySalesViewModel.class);
        binding.todaySalesToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        TodaySalesScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
    }

    @Override
    public void onResume() {
        super.onResume();
        viewModel.onResume();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void openReceipt(@NonNull String orderId) {
        Bundle args = new Bundle();
        args.putString(SaleReceiptViewModel.ARG_ORDER_ID, orderId);
        args.putBoolean(SaleReceiptViewModel.ARG_FROM_COUNTER, false);
        NavHostFragment.findNavController(this).navigate(R.id.actionTodaySalesToReceipt, args);
    }
}
