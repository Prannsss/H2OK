package com.h2ok.prannsss.app.ui.buyer.credit;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.h2ok.prannsss.app.databinding.FragmentBuyerCreditHistoryBinding;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/** Read-only history of the buyer's utang and borrowed gallons. Only renders state. */
@AndroidEntryPoint
public class CreditHistoryFragment extends Fragment {

    private FragmentBuyerCreditHistoryBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentBuyerCreditHistoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.creditHistoryToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        CreditHistoryViewModel viewModel = new ViewModelProvider(this).get(CreditHistoryViewModel.class);
        CreditHistoryScreen.bind(binding, viewModel, getViewLifecycleOwner());
    }

    @Override
    public void onDestroyView() {
        binding.creditHistoryUtangList.setAdapter(null);
        binding.creditHistoryGallonsList.setAdapter(null);
        binding = null;
        super.onDestroyView();
    }
}
