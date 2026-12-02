package com.h2ok.prannsss.app.ui.owner.counter;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.h2ok.prannsss.app.databinding.SheetPaymentBinding;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;

import com.h2ok.prannsss.app.ui.motion.Haptics;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Bottom sheet that takes the payment for the cart: cash, GCash or Maya (demo) or utang. It lives
 * in the counter fragment, which hears about a saved sale through {@link Listener}.
 */
@AndroidEntryPoint
public class PaymentSheet extends CounterSheet implements PaymentScreen.Host,
        CustomerPickerSheet.Listener {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "CounterPaymentSheet";

    /** Hears that the sale was saved. */
    @FunctionalInterface
    public interface Listener {
        /**
         * Called after the sale is saved, before the sheet closes.
         *
         * @param order the saved order
         */
        void onSaleCompleted(@NonNull Order order);
    }

    @Inject
    Haptics haptics;

    private SheetPaymentBinding binding;
    private PaymentViewModel viewModel;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetPaymentBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(PaymentViewModel.class);
        if (!viewModel.isStarted()) {
            SaleContext sale = new ViewModelProvider(requireParentFragment())
                    .get(CounterViewModel.class).saleContext();
            if (sale == null) {
                dismissAllowingStateLoss();
                return;
            }
            viewModel.start(sale);
        }
        guardUnsavedChanges(viewModel::isDirty);
        PaymentScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
        viewModel.getState().observe(getViewLifecycleOwner(), state -> refreshGuard());
    }

    @Override
    public void chooseCustomer() {
        if (getChildFragmentManager().findFragmentByTag(CustomerPickerSheet.TAG) == null) {
            new CustomerPickerSheet().show(getChildFragmentManager(), CustomerPickerSheet.TAG);
        }
    }

    @Override
    public void requestClose() {
        closeAskingIfDirty();
    }

    @Override
    public void onSaleCompleted(@NonNull Order order) {
        if (binding != null) {
            haptics.confirm(binding.getRoot());
        }
        Fragment parent = getParentFragment();
        if (parent instanceof Listener) {
            ((Listener) parent).onSaleCompleted(order);
        }
        dismissAllowingStateLoss();
    }

    @Override
    public void onCustomerChosen(@NonNull Customer customer) {
        viewModel.selectCustomer(customer);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
