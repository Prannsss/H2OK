package com.h2ok.prannsss.app.ui.owner.orders;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentOwnerOrderDetailBinding;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

import java.time.Clock;

import javax.inject.Inject;

/**
 * One order for the owner: customer with Call and Text, address, items, payment, timeline and the
 * actions at the bottom. It follows the order live.
 */
@AndroidEntryPoint
public class OwnerOrderDetailFragment extends Fragment implements OwnerOrderDetailScreen.Host {

    private static final String DIAL_SCHEME = "tel:";
    private static final String SMS_SCHEME = "sms:";

    @Inject
    Clock clock;

    private FragmentOwnerOrderDetailBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentOwnerOrderDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        OwnerOrderDetailViewModel viewModel = new ViewModelProvider(this)
                .get(OwnerOrderDetailViewModel.class);
        binding.orderDetailToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        OwnerOrderDetailScreen.bind(binding, viewModel, getViewLifecycleOwner(), this, clock);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void showNotice(@NonNull OrderNotice notice) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), OwnerOrderTexts.notice(requireContext(), notice),
                    Snackbar.LENGTH_LONG).show();
        }
    }

    @Override
    public void openSheet(@NonNull OrderSheetKind sheet, @NonNull String orderId) {
        OrderSheets.show(getChildFragmentManager(), sheet, orderId);
    }

    @Override
    public void dial(@NonNull PhoneNumber phone) {
        open(Intent.ACTION_DIAL, DIAL_SCHEME, phone);
    }

    @Override
    public void text(@NonNull PhoneNumber phone) {
        open(Intent.ACTION_SENDTO, SMS_SCHEME, phone);
    }

    private void open(String action, String scheme, PhoneNumber phone) {
        try {
            startActivity(new Intent(action, Uri.parse(scheme + phone.e164())));
        } catch (ActivityNotFoundException e) {
            if (binding != null) {
                Snackbar.make(binding.getRoot(), R.string.owner_order_detail_no_phone_app,
                        Snackbar.LENGTH_LONG).show();
            }
        }
    }
}
