package com.h2ok.prannsss.app.ui.owner.customers;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentCustomerProfileBinding;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * One customer: header with Call, Text and Edit, stats, the "Same person?" card, the Utang and
 * Gallons sections with their sheets, and the recent orders.
 */
@AndroidEntryPoint
public class CustomerProfileFragment extends Fragment implements CustomerProfileScreen.Host {

    private static final String ARG_ORDER_ID = "orderId";
    private static final String ARG_FROM_COUNTER = "fromCounter";

    private FragmentCustomerProfileBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentCustomerProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        CustomerProfileViewModel viewModel =
                new ViewModelProvider(this).get(CustomerProfileViewModel.class);
        binding.customerProfileToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        CustomerProfileScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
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
    public void openRecordPayment() {
        show(new CustomerPaymentSheet(), CustomerPaymentSheet.TAG);
    }

    @Override
    public void openAdjust() {
        show(new CustomerAdjustSheet(), CustomerAdjustSheet.TAG);
    }

    @Override
    public void openLend() {
        show(new CustomerLendSheet(), CustomerLendSheet.TAG);
    }

    @Override
    public void openReturn() {
        show(new CustomerReturnSheet(), CustomerReturnSheet.TAG);
    }

    @Override
    public void openEdit(@NonNull String customerId) {
        show(CustomerFormSheet.forCustomer(customerId), CustomerFormSheet.TAG);
    }

    @Override
    public void openHistory(@NonNull String customerId, boolean gallons) {
        Bundle args = new Bundle();
        args.putString(CustomerLedgerViewModel.ARG_CUSTOMER_ID, customerId);
        args.putBoolean(CustomerLedgerViewModel.ARG_SHOW_GALLONS, gallons);
        NavHostFragment.findNavController(this).navigate(R.id.actionCustomerProfileToLedger, args);
    }

    @Override
    public void call(@NonNull PhoneNumber number) {
        start(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number.e164())));
    }

    @Override
    public void text(@NonNull PhoneNumber number) {
        start(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + number.e164())));
    }

    /**
     * Opens the receipt of a walk-in sale. The owner shell wires this to the sales receipt; until
     * then it tells the owner that it is not connected yet.
     *
     * @param orderId the order id
     */
    @Override
    public void openReceipt(@NonNull String orderId) {
        Bundle args = new Bundle();
        args.putString(ARG_ORDER_ID, orderId);
        args.putBoolean(ARG_FROM_COUNTER, false);
        NavHostFragment.findNavController(this).navigate(R.id.actionGlobalSaleReceipt, args);
    }

    /**
     * Opens the detail of an app order. The owner shell wires this to the order detail; until then
     * it tells the owner that it is not connected yet.
     *
     * @param orderId the order id
     */
    @Override
    public void openOrder(@NonNull String orderId) {
        Bundle args = new Bundle();
        args.putString(ARG_ORDER_ID, orderId);
        NavHostFragment.findNavController(this).navigate(R.id.actionGlobalOwnerOrderDetail, args);
    }

    private void start(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            showMessage(R.string.customers_no_app_for_action);
        }
    }

    private void show(DialogFragment sheet, String tag) {
        if (getChildFragmentManager().findFragmentByTag(tag) == null) {
            sheet.show(getChildFragmentManager(), tag);
        }
    }
}
