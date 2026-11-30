package com.h2ok.prannsss.app.ui.buyer.orders;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentOrderTrackingBinding;
import com.h2ok.prannsss.app.databinding.ItemBuyerAmountRowBinding;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.order.OrderProgress;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.StatusTimelineView;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Renders {@link OrderTrackingViewModel} into the tracking layout and forwards the buyer's
 * actions. Cancel only shows while the order is PENDING and asks first through the {@link Host}.
 */
public final class OrderTrackingScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Shows a short message, for example in a Snackbar.
         *
         * @param messageRes the message
         */
        void showMessage(@StringRes int messageRes);

        /**
         * Asks "Are you sure you want to cancel WR-0043?" and runs the callback on yes.
         *
         * @param order the order that would be cancelled
         * @param onConfirm what to do when the buyer confirms
         */
        void confirmCancel(@NonNull Order order, @NonNull Runnable onConfirm);

        /**
         * Opens the phone dialer with the station's number.
         *
         * @param phone the number to dial
         */
        void dial(@NonNull PhoneNumber phone);
    }

    private final FragmentOrderTrackingBinding binding;
    private final OrderTrackingViewModel viewModel;
    private final Host host;
    private final Clock clock;
    private final Context context;
    @Nullable
    private OrderTracking latest;

    private OrderTrackingScreen(FragmentOrderTrackingBinding binding,
            OrderTrackingViewModel viewModel, Host host, Clock clock) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.clock = clock;
        this.context = binding.getRoot().getContext();
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     * @param clock tells today, for the times of the timeline
     */
    public static void bind(@NonNull FragmentOrderTrackingBinding binding,
            @NonNull OrderTrackingViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull Host host, @NonNull Clock clock) {
        OrderTrackingScreen screen = new OrderTrackingScreen(
                Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"),
                Objects.requireNonNull(host, "host"), Objects.requireNonNull(clock, "clock"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.trackingRetry.setOnClickListener(v -> viewModel.retry());
        binding.trackingCall.setOnClickListener(v -> {
            OrderTracking tracking = latest;
            if (tracking != null && tracking.getStationPhone() != null) {
                host.dial(tracking.getStationPhone());
            }
        });
        binding.trackingCancel.setOnClickListener(v -> {
            OrderTracking tracking = latest;
            if (tracking != null && tracking.isCancellable()) {
                host.confirmCancel(tracking.getOrder(), viewModel::cancelOrder);
            }
        });
        viewModel.getState().observe(owner, this::render);
        viewModel.getCancelling().observe(owner, busy -> {
            boolean working = Boolean.TRUE.equals(busy);
            binding.trackingCancelling.setVisibility(working ? View.VISIBLE : View.GONE);
            binding.trackingCancel.setEnabled(!working);
        });
        viewModel.getMessages().observe(owner, event -> {
            TrackingMessage message = event.consume();
            if (message != null) {
                host.showMessage(messageText(message));
            }
        });
    }

    private void render(UiState<OrderTracking> state) {
        boolean loaded = state.getStatus() == UiState.Status.SUCCESS && state.getData() != null;
        binding.trackingScroll.setVisibility(loaded ? View.VISIBLE : View.GONE);
        binding.trackingLoading.setVisibility(
                state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        boolean failed = state.getStatus() == UiState.Status.ERROR;
        binding.trackingError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (failed) {
            binding.trackingErrorText.setText(ErrorMessages.messageFor(
                    Objects.requireNonNull(state.getError(), "error")));
        }
        if (loaded) {
            latest = state.getData();
            show(state.getData());
        } else {
            latest = null;
        }
    }

    private void show(OrderTracking tracking) {
        Order order = tracking.getOrder();
        binding.trackingFulfilment.setText(BuyerOrderLabels.fulfilmentLabel(order.getFulfilment()));
        binding.trackingNumber.setText(order.getNumber().getValue());
        binding.trackingStatusChip.setText(BuyerOrderLabels.statusLabel(order));
        binding.trackingStatusChip.setTone(BuyerOrderLabels.tone(order.getStatus()));
        showWhereAndWhen(order);
        showItems(order);
        showPayment(order);
        showTimeline(order);
        binding.trackingCall.setVisibility(tracking.getStationPhone() == null ? View.GONE : View.VISIBLE);
        binding.trackingCancel.setVisibility(tracking.isCancellable() ? View.VISIBLE : View.GONE);
    }

    private void showWhereAndWhen(Order order) {
        Instant now = clock.instant();
        String slot = BuyerOrderLabels.slotWindow(context, order, now);
        if (order.getDeliveryAddress() != null) {
            binding.trackingAddress.setText(order.getDeliveryAddress().singleLine());
        } else {
            binding.trackingAddress.setText(R.string.buyer_tracking_pickup_here);
        }
        binding.trackingSlot.setText(slot);
        binding.trackingSlot.setVisibility(slot == null ? View.GONE : View.VISIBLE);
    }

    private void showItems(Order order) {
        ViewGroup items = binding.trackingItems;
        items.removeAllViews();
        for (OrderLine line : order.getLines()) {
            addRow(items, context.getString(R.string.buyer_tracking_line, line.getQty(), line.getName()),
                    PesoFormatter.format(line.getLineTotalCentavos()), false);
        }
        ViewGroup totals = binding.trackingTotals;
        totals.removeAllViews();
        addRow(totals, context.getString(R.string.buyer_tracking_subtotal),
                PesoFormatter.format(order.getSubtotalCentavos()), false);
        if (order.getDeliveryFeeCentavos() > 0) {
            addRow(totals, context.getString(R.string.buyer_tracking_delivery_fee),
                    PesoFormatter.format(order.getDeliveryFeeCentavos()), false);
        }
        if (order.getFetchFeeCentavos() > 0) {
            addRow(totals, context.getString(R.string.buyer_tracking_fetch_fee),
                    PesoFormatter.format(order.getFetchFeeCentavos()), false);
        }
        if (order.getDepositCentavos() > 0) {
            addRow(totals, context.getString(R.string.buyer_tracking_deposit, order.getBorrowedGallons()),
                    PesoFormatter.format(order.getDepositCentavos()), false);
        }
        addRow(totals, context.getString(R.string.buyer_tracking_total),
                PesoFormatter.format(order.getTotalCentavos()), true);
    }

    private void addRow(ViewGroup parent, String label, String value, boolean emphasized) {
        ItemBuyerAmountRowBinding row = ItemBuyerAmountRowBinding.inflate(
                LayoutInflater.from(context), parent, false);
        row.amountLabel.setText(label);
        row.amountValue.setText(value);
        if (emphasized) {
            row.amountLabel.setTextAppearance(R.style.TextAppearance_H2OK_TitleMedium_Emphasized);
            row.amountValue.setTextAppearance(R.style.TextAppearance_H2OK_TitleMedium_Emphasized);
        }
        parent.addView(row.getRoot());
    }

    private void showPayment(Order order) {
        binding.trackingPaymentMethod.setText(BuyerOrderLabels.paymentMethodLabel(order.getPaymentMethod()));
        String ref = order.getPaymentRef();
        binding.trackingPaymentRef.setText(ref == null ? null
                : context.getString(R.string.buyer_tracking_payment_ref, ref));
        binding.trackingPaymentRef.setVisibility(ref == null ? View.GONE : View.VISIBLE);
        binding.trackingPaymentChip.setText(BuyerOrderLabels.paymentStatusLabel(order));
        binding.trackingPaymentChip.setTone(BuyerOrderLabels.paymentTone(order));
    }

    private void showTimeline(Order order) {
        Instant now = clock.instant();
        List<StatusTimelineView.Step> steps = new ArrayList<>();
        for (OrderProgress.Step step : OrderProgress.steps(order)) {
            String time = step.getAt() == null ? null : BuyerOrderLabels.statusTime(step.getAt(), now);
            steps.add(new StatusTimelineView.Step(
                    context.getString(BuyerOrderLabels.statusLabel(step.getStatus(), order.getFulfilment())),
                    time, viewState(step.getState())));
        }
        binding.trackingTimeline.setSteps(steps);
    }

    private static StatusTimelineView.State viewState(OrderProgress.State state) {
        switch (state) {
            case DONE:
                return StatusTimelineView.State.DONE;
            case CURRENT:
                return StatusTimelineView.State.CURRENT;
            case UPCOMING:
            default:
                return StatusTimelineView.State.UPCOMING;
        }
    }

    @StringRes
    private static int messageText(TrackingMessage message) {
        switch (message) {
            case ORDER_CANCELLED:
                return R.string.buyer_tracking_cancelled;
            case CANNOT_CANCEL:
                return R.string.buyer_tracking_cannot_cancel;
            case ERROR_NEEDS_INTERNET:
                return ErrorMessages.messageFor(AppError.Kind.NETWORK);
            case ERROR_GENERIC:
            default:
                return ErrorMessages.messageFor(AppError.Kind.UNKNOWN);
        }
    }
}
