package com.h2ok.prannsss.app.ui.buyer.order;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.h2ok.prannsss.app.BuildConfig;
import com.h2ok.prannsss.app.databinding.SheetDemoPayBinding;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Bottom sheet that pretends to take a GCash or Maya payment. Neutral on purpose: no logos or brand
 * colors, a clear demo banner. Debug builds get a "Simulate failure" switch. The parent fragment
 * hears about success through {@link Listener}.
 */
@AndroidEntryPoint
public class DemoPaySheet extends BottomSheetDialogFragment implements DemoPayScreen.Host {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "OrderDemoPaySheet";

    private static final String ARG_METHOD = "method";
    private static final String ARG_AMOUNT = "amount";

    /** Hears that the demo payment went through. */
    @FunctionalInterface
    public interface Listener {
        /** Called once after the fake payment succeeded, before the sheet closes. */
        void onDemoPaid();
    }

    private SheetDemoPayBinding binding;
    private DemoPayViewModel viewModel;

    /**
     * Creates the sheet for a request.
     *
     * @param request the wallet and the amount
     * @return the sheet, not yet shown
     */
    @NonNull
    public static DemoPaySheet newInstance(@NonNull DemoPayRequest request) {
        Bundle args = new Bundle();
        args.putString(ARG_METHOD, request.getMethod().name());
        args.putLong(ARG_AMOUNT, request.getAmountCentavos());
        DemoPaySheet sheet = new DemoPaySheet();
        sheet.setArguments(args);
        return sheet;
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetDemoPayBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Bundle args = requireArguments();
        DemoPayRequest request = new DemoPayRequest(PaymentMethod.valueOf(args.getString(ARG_METHOD)),
                args.getLong(ARG_AMOUNT));
        viewModel = new ViewModelProvider(this).get(DemoPayViewModel.class);
        DemoPayScreen.bind(binding, viewModel, getViewLifecycleOwner(), this, request, BuildConfig.DEBUG);
        viewModel.getState().observe(getViewLifecycleOwner(),
                state -> setCancelable(state != DemoPayState.PROCESSING && state != DemoPayState.SUCCESS));
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog instanceof BottomSheetDialog) {
            BottomSheetBehavior<?> behavior = ((BottomSheetDialog) dialog).getBehavior();
            behavior.setSkipCollapsed(true);
            behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        }
    }

    @Override
    public void onDemoPaid() {
        Fragment parent = getParentFragment();
        if (parent instanceof Listener) {
            ((Listener) parent).onDemoPaid();
        }
        dismissAllowingStateLoss();
    }

    @Override
    public void requestClose() {
        dismiss();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
