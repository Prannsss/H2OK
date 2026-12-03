package com.h2ok.prannsss.app.ui.buyer.orders;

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
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentOrderTrackingBinding;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

import java.time.Clock;

import javax.inject.Inject;

/** Order tracking: the order, a live status timeline, Call the station and Cancel while PENDING. */
@AndroidEntryPoint
public class OrderTrackingFragment extends Fragment implements OrderTrackingScreen.Host {

    private static final String DIAL_SCHEME = "tel:";

    @Inject
    Clock clock;

    private FragmentOrderTrackingBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentOrderTrackingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        OrderTrackingViewModel viewModel = new ViewModelProvider(this).get(OrderTrackingViewModel.class);
        binding.trackingToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        OrderTrackingScreen.bind(binding, viewModel, getViewLifecycleOwner(), this, clock);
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
    public void confirmCancel(@NonNull Order order, @NonNull Runnable onConfirm) {
        ConfirmDialog.with(requireContext())
                .action(R.string.confirm_action_cancel_order, order.getNumber().getValue())
                .message(order.getPaymentMethod().isDemo()
                        ? R.string.buyer_tracking_cancel_message_demo
                        : R.string.buyer_tracking_cancel_message)
                .confirmLabel(R.string.buyer_tracking_cancel)
                .cancelLabel(R.string.buyer_tracking_keep_order)
                .destructive(true)
                .onConfirm(onConfirm::run)
                .show();
    }

    @Override
    public void dial(@NonNull PhoneNumber phone) {
        Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse(DIAL_SCHEME + phone.e164()));
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            showMessage(R.string.buyer_tracking_no_dialer);
        }
    }
}
