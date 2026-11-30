package com.h2ok.prannsss.app.ui.buyer.order;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.SheetDemoPayBinding;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.util.Objects;

/**
 * Renders {@link DemoPayViewModel} into the demo pay sheet: a neutral sheet with a clear demo
 * banner, the amount, a Pay button and the fake processing time. No brand colors or logos.
 */
public final class DemoPayScreen {

    /** What the screen needs from the sheet it lives in. */
    public interface Host {
        /** The demo payment went through; called once. */
        void onDemoPaid();

        /** Closes the sheet. */
        void requestClose();
    }

    private final SheetDemoPayBinding binding;
    private final DemoPayViewModel viewModel;
    private final Host host;
    private final DemoPayRequest request;
    private final Context context;
    private boolean notifiedPaid;

    private DemoPayScreen(SheetDemoPayBinding binding, DemoPayViewModel viewModel, Host host,
            DemoPayRequest request) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.request = request;
        this.context = binding.getRoot().getContext();
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated sheet
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the sheet helper
     * @param request the wallet and the amount
     * @param debugOptions true in debug builds: shows the "Simulate failure" switch
     */
    public static void bind(@NonNull SheetDemoPayBinding binding, @NonNull DemoPayViewModel viewModel,
            @NonNull LifecycleOwner owner, @NonNull Host host, @NonNull DemoPayRequest request,
            boolean debugOptions) {
        DemoPayScreen screen = new DemoPayScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"),
                Objects.requireNonNull(request, "request"));
        screen.setUp(Objects.requireNonNull(owner, "owner"), debugOptions);
    }

    private void setUp(LifecycleOwner owner, boolean debugOptions) {
        int walletName = request.getMethod() == PaymentMethod.MAYA ? R.string.order_pay_maya
                : R.string.order_pay_gcash;
        binding.demoPayTitle.setText(context.getString(R.string.order_demo_title, context.getString(walletName)));
        binding.demoPayAmount.setAmount(request.getAmountCentavos());
        binding.demoPayConfirm.setText(context.getString(R.string.order_demo_pay,
                PesoFormatter.format(request.getAmountCentavos())));
        binding.demoPaySimulateFailure.setVisibility(debugOptions ? View.VISIBLE : View.GONE);
        binding.demoPaySimulateFailure.setChecked(viewModel.isSimulateFailure());
        binding.demoPaySimulateFailure.setOnCheckedChangeListener((button, checked) ->
                viewModel.setSimulateFailure(checked));
        binding.demoPayConfirm.setOnClickListener(v -> viewModel.pay());
        binding.demoPayCancel.setOnClickListener(v -> host.requestClose());
        viewModel.getState().observe(owner, this::render);
    }

    private void render(DemoPayState state) {
        boolean processing = state == DemoPayState.PROCESSING;
        binding.demoPayProgress.setVisibility(processing ? View.VISIBLE : View.GONE);
        binding.demoPayConfirm.setEnabled(state == DemoPayState.IDLE || state == DemoPayState.FAILED);
        binding.demoPayCancel.setEnabled(!processing && state != DemoPayState.SUCCESS);
        binding.demoPaySimulateFailure.setEnabled(!processing && state != DemoPayState.SUCCESS);
        int statusRes;
        int color = com.google.android.material.R.attr.colorOnSurface;
        switch (state) {
            case PROCESSING:
                statusRes = R.string.order_demo_processing;
                break;
            case SUCCESS:
                statusRes = R.string.order_demo_success;
                break;
            case FAILED:
                statusRes = R.string.order_demo_failed;
                color = androidx.appcompat.R.attr.colorError;
                break;
            default:
                statusRes = 0;
                break;
        }
        binding.demoPayStatus.setVisibility(statusRes == 0 ? View.GONE : View.VISIBLE);
        if (statusRes != 0) {
            binding.demoPayStatus.setText(statusRes);
            binding.demoPayStatus.setTextColor(MaterialColors.getColor(binding.demoPayStatus, color));
        }
        if (state == DemoPayState.SUCCESS && !notifiedPaid) {
            notifiedPaid = true;
            host.onDemoPaid();
        }
    }
}
