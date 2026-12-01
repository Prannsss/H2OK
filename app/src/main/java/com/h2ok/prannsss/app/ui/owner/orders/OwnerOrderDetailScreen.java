package com.h2ok.prannsss.app.ui.owner.orders;

import android.content.Context;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentOwnerOrderDetailBinding;
import com.h2ok.prannsss.app.databinding.ItemBuyerAmountRowBinding;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.order.OrderAction;
import com.h2ok.prannsss.app.domain.order.OrderProgress;
import com.h2ok.prannsss.app.ui.buyer.orders.BuyerOrderLabels;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.StatusTimelineView;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Renders {@link OwnerOrderDetailViewModel} into the order detail layout and forwards the owner's
 * actions. The fragment supplies a {@link Host} for what needs a window.
 */
public final class OwnerOrderDetailScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host extends OrderNoticeHost {
        /**
         * Opens a sheet that works on the order.
         *
         * @param sheet which sheet
         * @param orderId the order
         */
        void openSheet(@NonNull OrderSheetKind sheet, @NonNull String orderId);

        /**
         * Opens the phone dialer with the number.
         *
         * @param phone the number to dial
         */
        void dial(@NonNull PhoneNumber phone);

        /**
         * Opens the messaging app with a new text to the number.
         *
         * @param phone the number to text
         */
        void text(@NonNull PhoneNumber phone);
    }

    private final FragmentOwnerOrderDetailBinding binding;
    private final OwnerOrderDetailViewModel viewModel;
    private final Host host;
    private final Clock clock;
    private final Context context;
    @Nullable
    private OrderDetail latest;

    private OwnerOrderDetailScreen(FragmentOwnerOrderDetailBinding binding,
            OwnerOrderDetailViewModel viewModel, Host host, Clock clock) {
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
    public static void bind(@NonNull FragmentOwnerOrderDetailBinding binding,
            @NonNull OwnerOrderDetailViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull Host host, @NonNull Clock clock) {
        OwnerOrderDetailScreen screen = new OwnerOrderDetailScreen(
                Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"),
                Objects.requireNonNull(clock, "clock"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.orderDetailRetry.setOnClickListener(v -> viewModel.retry());
        binding.orderDetailPrimary.setOnClickListener(v -> viewModel.onPrimaryAction());
        binding.orderDetailMore.setOnClickListener(v -> showOverflow());
        binding.orderDetailCall.setOnClickListener(v -> {
            if (latest != null && latest.getMobile() != null) {
                host.dial(latest.getMobile());
            }
        });
        binding.orderDetailText.setOnClickListener(v -> {
            if (latest != null && latest.getMobile() != null) {
                host.text(latest.getMobile());
            }
        });
        viewModel.getState().observe(owner, this::render);
        viewModel.getEvents().observe(owner, event -> {
            OrderEvent value = event.consume();
            if (value == null) {
                return;
            }
            if (value.getNotice() != null) {
                host.showNotice(value.getNotice());
            } else if (value.getSheet() != null && value.getOrderId() != null) {
                host.openSheet(value.getSheet(), value.getOrderId());
            }
        });
    }

    private void render(UiState<OrderDetail> state) {
        boolean loaded = state.getStatus() == UiState.Status.SUCCESS && state.getData() != null;
        binding.orderDetailScroll.setVisibility(loaded ? View.VISIBLE : View.GONE);
        binding.orderDetailLoading.setVisibility(
                state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        boolean failed = state.getStatus() == UiState.Status.ERROR;
        binding.orderDetailError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (failed) {
            binding.orderDetailErrorText.setText(ErrorMessages.messageFor(
                    Objects.requireNonNull(state.getError(), "error")));
        }
        if (!loaded) {
            latest = null;
            binding.orderDetailActionBar.setVisibility(View.GONE);
            return;
        }
        OrderDetail detail = Objects.requireNonNull(state.getData());
        latest = detail;
        Order order = detail.getOrder();
        Instant now = clock.instant();
        showHeader(order, now);
        showReason(order, now);
        showCustomer(detail);
        showWhereAndWhen(order, now);
        showRiderNote(order);
        showItems(order);
        showPayment(order);
        showTimeline(order, now);
        showActions(detail);
    }

    private void showHeader(Order order, Instant now) {
        binding.orderDetailFulfilment.setText(BuyerOrderLabels.fulfilmentLabel(order.getFulfilment()));
        binding.orderDetailNumber.setText(order.getNumber().getValue());
        binding.orderDetailPlaced.setText(context.getString(R.string.owner_order_detail_placed,
                BuyerOrderLabels.statusTime(order.getCreatedAt(), now)));
        binding.orderDetailStatus.setText(OwnerOrderTexts.statusLabel(order.getStatus()));
        binding.orderDetailStatus.setTone(BuyerOrderLabels.tone(order.getStatus()));
        binding.orderDetailScheduled.setVisibility(order.isScheduled() ? View.VISIBLE : View.GONE);
    }

    private void showReason(Order order, Instant now) {
        String title = null;
        String text = null;
        if (order.getStatus() == OrderStatus.DECLINED && order.getDeclineReason() != null) {
            title = context.getString(R.string.owner_order_detail_declined);
            text = withNote(context.getString(
                    OwnerOrderTexts.declineReasonLabel(order.getDeclineReason())), order.getDeclineNote());
        } else if (order.getStatus() == OrderStatus.VOIDED && order.getVoidReason() != null) {
            title = context.getString(R.string.owner_order_detail_voided);
            text = withNote(context.getString(
                    OwnerOrderTexts.voidReasonLabel(order.getVoidReason())), order.getVoidNote());
        }
        binding.orderDetailReasonCard.setVisibility(title == null ? View.GONE : View.VISIBLE);
        binding.orderDetailReasonTitle.setText(title);
        binding.orderDetailReasonText.setText(text);
    }

    private String withNote(String reason, @Nullable String note) {
        return note == null || note.isBlank() ? reason
                : context.getString(R.string.owner_order_detail_reason_note, reason, note.trim());
    }

    private void showCustomer(OrderDetail detail) {
        Order order = detail.getOrder();
        String name = order.getCustomerName();
        binding.orderDetailCustomer.setText(name == null || name.isBlank()
                ? context.getString(R.string.owner_orders_customer_unknown) : name);
        PhoneNumber mobile = detail.getMobile();
        binding.orderDetailMobile.setText(mobile == null ? null : mobile.display());
        binding.orderDetailMobile.setVisibility(mobile == null ? View.GONE : View.VISIBLE);
        binding.orderDetailContactRow.setVisibility(mobile == null ? View.GONE : View.VISIBLE);
    }

    private void showWhereAndWhen(Order order, Instant now) {
        if (order.getDeliveryAddress() != null) {
            binding.orderDetailAddress.setText(order.getDeliveryAddress().singleLine());
        } else {
            binding.orderDetailAddress.setText(R.string.buyer_tracking_pickup_here);
        }
        String landmark = OwnerOrderTexts.landmark(order);
        binding.orderDetailLandmark.setText(landmark == null ? null
                : context.getString(R.string.owner_orders_landmark, landmark));
        binding.orderDetailLandmark.setVisibility(landmark == null ? View.GONE : View.VISIBLE);
        String slot = BuyerOrderLabels.slotWindow(context, order, now);
        binding.orderDetailSlot.setText(slot);
        binding.orderDetailSlot.setVisibility(slot == null ? View.GONE : View.VISIBLE);
    }

    private void showRiderNote(Order order) {
        String note = order.getRiderNote();
        boolean has = note != null && !note.isBlank();
        binding.orderDetailRiderCard.setVisibility(has ? View.VISIBLE : View.GONE);
        binding.orderDetailRiderNote.setText(has ? note : null);
    }

    private void showItems(Order order) {
        ViewGroup items = binding.orderDetailItems;
        items.removeAllViews();
        for (OrderLine line : order.getLines()) {
            addRow(items, context.getString(R.string.buyer_tracking_line, line.getQty(), line.getName()),
                    PesoFormatter.format(line.getLineTotalCentavos()), false);
        }
        ViewGroup totals = binding.orderDetailTotals;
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

    private void showPayment(Order order) {
        ViewGroup rows = binding.orderDetailPaymentRows;
        rows.removeAllViews();
        addRow(rows, context.getString(R.string.owner_order_detail_pay_method),
                context.getString(OwnerOrderTexts.paymentMethodLabel(order.getPaymentMethod())), false);
        addRow(rows, context.getString(R.string.owner_order_detail_pay_status),
                context.getString(OwnerOrderTexts.paymentStatusLabel(order)), false);
        if (order.getPaymentRef() != null) {
            addRow(rows, context.getString(R.string.owner_order_detail_pay_ref), order.getPaymentRef(), false);
        }
        if (order.getCashReceivedCentavos() != null) {
            addRow(rows, context.getString(R.string.owner_order_detail_pay_cash),
                    PesoFormatter.format(order.getCashReceivedCentavos()), false);
        }
        if (order.getChangeCentavos() != null) {
            addRow(rows, context.getString(R.string.owner_order_detail_pay_change),
                    PesoFormatter.format(order.getChangeCentavos()), false);
        }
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

    private void showTimeline(Order order, Instant now) {
        List<StatusTimelineView.Step> steps = new ArrayList<>();
        for (OrderProgress.Step step : OrderProgress.steps(order)) {
            String time = step.getAt() == null ? null : BuyerOrderLabels.statusTime(step.getAt(), now);
            steps.add(new StatusTimelineView.Step(
                    context.getString(OwnerOrderTexts.timelineLabel(step.getStatus())), time,
                    viewState(step.getState())));
        }
        binding.orderDetailTimeline.setSteps(steps);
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

    private void showActions(OrderDetail detail) {
        OrderAction primary = detail.getPrimaryAction();
        boolean hasMore = !detail.getOverflow().isEmpty();
        binding.orderDetailActionBar.setVisibility(primary != null || hasMore ? View.VISIBLE : View.GONE);
        binding.orderDetailPrimary.setVisibility(primary == null ? View.GONE : View.VISIBLE);
        if (primary != null) {
            binding.orderDetailPrimary.setText(OwnerOrderTexts.actionLabel(primary));
        }
        binding.orderDetailMore.setVisibility(hasMore ? View.VISIBLE : View.GONE);
    }

    private void showOverflow() {
        OrderDetail detail = latest;
        if (detail == null || detail.getOverflow().isEmpty()) {
            return;
        }
        PopupMenu menu = new PopupMenu(context, binding.orderDetailMore);
        int error = MaterialColors.getColor(binding.getRoot(), androidx.appcompat.R.attr.colorError);
        List<OrderDetail.Overflow> items = detail.getOverflow();
        for (int i = 0; i < items.size(); i++) {
            OrderDetail.Overflow item = items.get(i);
            SpannableString title = new SpannableString(
                    context.getString(OwnerOrderTexts.overflowLabel(item, detail.getOrder())));
            if (item != OrderDetail.Overflow.RIDER_NOTE) {
                title.setSpan(new ForegroundColorSpan(error), 0, title.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            menu.getMenu().add(Menu.NONE, i, i, title);
        }
        menu.setOnMenuItemClickListener(clicked -> {
            viewModel.onOverflow(items.get(clicked.getItemId()));
            return true;
        });
        menu.show();
    }
}
