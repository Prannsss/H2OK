package com.h2ok.prannsss.app.ui.owner.sales;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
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
import com.h2ok.prannsss.app.databinding.FragmentSaleReceiptBinding;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

import java.io.File;
import java.io.IOException;

import javax.inject.Inject;

/** A sale's receipt: share it as an image, start a new sale, or void it. */
@AndroidEntryPoint
public class SaleReceiptFragment extends Fragment implements SaleReceiptScreen.Host {

    private static final String TAG = "SaleReceiptFragment";

    @Inject
    ReceiptRenderer renderer;

    private FragmentSaleReceiptBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentSaleReceiptBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SaleReceiptViewModel viewModel =
                new ViewModelProvider(this).get(SaleReceiptViewModel.class);
        binding.saleReceiptToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        SaleReceiptScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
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
    public void share(@NonNull ReceiptModel receipt) {
        try {
            File image = renderer.renderToFile(receipt);
            Intent chooser = ReceiptShare.chooser(requireContext(), image,
                    getString(R.string.sales_receipt_share_subject, receipt.getNumberText()),
                    getString(R.string.sales_receipt_share_chooser));
            startActivity(chooser);
        } catch (IOException | IllegalArgumentException | ActivityNotFoundException e) {
            Log.w(TAG, "Could not share the receipt", e);
            showMessage(R.string.sales_receipt_share_failed);
        }
    }

    @Override
    public void startNewSale() {
        NavHostFragment.findNavController(this).navigateUp();
    }

    @Override
    public void openVoid() {
        if (getChildFragmentManager().findFragmentByTag(VoidSheet.TAG) == null) {
            new VoidSheet().show(getChildFragmentManager(), VoidSheet.TAG);
        }
    }
}
