package com.h2ok.prannsss.app.ui.owner.counter;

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
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentCounterBinding;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * The owner's Counter tab: tap products into the cart, then charge. Saving a sale clears the cart
 * and hands the new order to {@link #openReceipt(String)}.
 */
@AndroidEntryPoint
public class CounterFragment extends Fragment implements CounterScreen.Host, PaymentSheet.Listener {

    private FragmentCounterBinding binding;
    private CounterViewModel viewModel;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forTab(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentCounterBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(CounterViewModel.class);
        ScreenVisibility.bind(getViewLifecycleOwner(), viewModel);
        CounterScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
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

    @Override
    public void openPayment() {
        if (viewModel.saleContext() != null
                && getChildFragmentManager().findFragmentByTag(PaymentSheet.TAG) == null) {
            new PaymentSheet().show(getChildFragmentManager(), PaymentSheet.TAG);
        }
    }

    /** Opens Today's sales from the Today button. */
    @Override
    public void openTodaySales() {
        NavHostFragment.findNavController(this).navigate(R.id.actionCounterToTodaySales);
    }

    @Override
    public void onSaleCompleted(@NonNull Order order) {
        viewModel.clear();
        openReceipt(order.getId());
    }

    /**
     * Opens the receipt of a sale that was just saved; the cart is already empty. The receipt's
     * "New sale" button comes back here.
     *
     * @param orderId the saved order's id
     */
    public void openReceipt(@NonNull String orderId) {
        Bundle args = new Bundle();
        args.putString("orderId", orderId);
        args.putBoolean("fromCounter", true);
        NavHostFragment.findNavController(this).navigate(R.id.actionCounterToReceipt, args);
    }
}
