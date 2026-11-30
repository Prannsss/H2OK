package com.h2ok.prannsss.app.ui.buyer.home;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentBuyerHomeBinding;

import dagger.hilt.android.AndroidEntryPoint;

import java.time.Clock;

import javax.inject.Inject;

/**
 * Buyer Home tab. The taps are hooks: until the ordering screens are connected they only show a
 * message, see {@link #openTracking}, {@link #openReorder} and {@link #openNewOrder}.
 */
@AndroidEntryPoint
public class BuyerHomeFragment extends Fragment implements BuyerHomeScreen.Host {

    @Inject
    Clock clock;

    private final Handler ticker = new Handler(Looper.getMainLooper());
    private FragmentBuyerHomeBinding binding;
    private BuyerHomeViewModel viewModel;
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            viewModel.refresh();
            ticker.postDelayed(this, viewModel.millisUntilNextMinute());
        }
    };

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentBuyerHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(BuyerHomeViewModel.class);
        BuyerHomeScreen.bind(binding, viewModel, getViewLifecycleOwner(), this, clock);
    }

    @Override
    public void onStart() {
        super.onStart();
        ticker.post(refresh);
    }

    @Override
    public void onStop() {
        ticker.removeCallbacks(refresh);
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    /** Hook: opens the tracking screen of an order. Not connected yet. */
    @Override
    public void openTracking(@NonNull String orderId) {
        showMessage(R.string.buyer_home_hook_tracking);
    }

    /** Hook: starts a new order pre-filled from a past order. Not connected yet. */
    @Override
    public void openReorder(@NonNull String orderId) {
        showMessage(R.string.buyer_home_hook_reorder);
    }

    /** Hook: starts a new, empty order. Not connected yet. */
    @Override
    public void openNewOrder() {
        showMessage(R.string.buyer_home_hook_new_order);
    }

    private void showMessage(@StringRes int message) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT).show();
        }
    }
}
