package com.h2ok.prannsss.app.ui.owner.orders;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentOwnerOrdersBinding;
import com.h2ok.prannsss.app.ui.motion.ListMotion;
import com.h2ok.prannsss.app.domain.order.OrderQueue;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.Objects;

/**
 * Renders {@link OwnerOrdersViewModel} into the Orders tab and forwards the owner's taps. The
 * fragment supplies a {@link Host} for what needs a window.
 */
public final class OwnerOrdersScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host extends OrderNoticeHost {
        /**
         * Opens the detail screen of an order.
         *
         * @param orderId the order
         */
        void openOrder(@NonNull String orderId);

        /**
         * Opens a sheet that works on an order.
         *
         * @param sheet which sheet
         * @param orderId the order
         */
        void openSheet(@NonNull OrderSheetKind sheet, @NonNull String orderId);
    }

    private static final int MAX_SEGMENT_LINES = 3;

    private final FragmentOwnerOrdersBinding binding;
    private final OwnerOrdersViewModel viewModel;
    private final Host host;
    private final Context context;
    private final OrdersAdapter adapter;
    private boolean rendering;

    private ListMotion listMotion;

    private OwnerOrdersScreen(FragmentOwnerOrdersBinding binding, OwnerOrdersViewModel viewModel,
            Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
        this.adapter = new OrdersAdapter(host::openOrder, viewModel::onPrimaryAction);
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentOwnerOrdersBinding binding,
            @NonNull OwnerOrdersViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull Host host) {
        OwnerOrdersScreen screen = new OwnerOrdersScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.ownerOrdersList.setLayoutManager(new LinearLayoutManager(context));
        binding.ownerOrdersList.setAdapter(adapter);
        listMotion = ListMotion.attach(binding.ownerOrdersList, owner);
        for (com.google.android.material.button.MaterialButton segment : new com.google.android.material.button.MaterialButton[] {
                binding.ownerOrdersSegmentNew, binding.ownerOrdersSegmentActive,
                binding.ownerOrdersSegmentDone}) {
            segment.setSingleLine(false);
            segment.setMaxLines(MAX_SEGMENT_LINES);
            segment.setEllipsize(null);
        }
        binding.ownerOrdersRetry.setOnClickListener(v -> viewModel.retry());
        binding.ownerOrdersSegments.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked && !rendering) {
                viewModel.selectSegment(segmentOf(checkedId));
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

    private void render(UiState<OrdersContent> state) {
        OrdersContent content = state.getData();
        boolean showList = state.getStatus() == UiState.Status.SUCCESS && content != null
                && !content.getCards().isEmpty();
        boolean showEmpty = state.getStatus() == UiState.Status.SUCCESS && content != null
                && content.getCards().isEmpty();
        binding.ownerOrdersLoading.setVisibility(
                state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.ownerOrdersError.setVisibility(
                state.getStatus() == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        binding.ownerOrdersList.setVisibility(showList ? View.VISIBLE : View.GONE);
        binding.ownerOrdersEmpty.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
        if (state.getStatus() == UiState.Status.ERROR) {
            binding.ownerOrdersErrorText.setText(ErrorMessages.messageFor(
                    Objects.requireNonNull(state.getError(), "error")));
        }
        if (content == null || state.getStatus() != UiState.Status.SUCCESS) {
            return;
        }
        rendering = true;
        try {
            binding.ownerOrdersSegmentNew.setText(context.getString(
                    R.string.owner_orders_segment_new_count, content.getNewCount()));
            binding.ownerOrdersSegmentActive.setText(context.getString(
                    R.string.owner_orders_segment_active_count, content.getActiveCount()));
            binding.ownerOrdersSegmentDone.setText(R.string.owner_orders_segment_done);
            int checked = buttonOf(content.getSegment());
            if (binding.ownerOrdersSegments.getCheckedButtonId() != checked) {
                binding.ownerOrdersSegments.check(checked);
            }
        } finally {
            rendering = false;
        }
        adapter.submitList(content.getCards());
        listMotion.onSubmitted();
        showEmptyTexts(content.getSegment());
    }

    private void showEmptyTexts(OrderQueue.Segment segment) {
        binding.ownerOrdersEmptyTitle.setText(emptyTitle(segment));
        binding.ownerOrdersEmptyBody.setText(emptyBody(segment));
    }

    private static OrderQueue.Segment segmentOf(int buttonId) {
        if (buttonId == R.id.ownerOrdersSegmentActive) {
            return OrderQueue.Segment.ACTIVE;
        }
        if (buttonId == R.id.ownerOrdersSegmentDone) {
            return OrderQueue.Segment.DONE;
        }
        return OrderQueue.Segment.NEW;
    }

    private static int buttonOf(OrderQueue.Segment segment) {
        switch (segment) {
            case ACTIVE:
                return R.id.ownerOrdersSegmentActive;
            case DONE:
                return R.id.ownerOrdersSegmentDone;
            case NEW:
            default:
                return R.id.ownerOrdersSegmentNew;
        }
    }

    @StringRes
    private static int emptyTitle(OrderQueue.Segment segment) {
        switch (segment) {
            case ACTIVE:
                return R.string.owner_orders_empty_active_title;
            case DONE:
                return R.string.owner_orders_empty_done_title;
            case NEW:
            default:
                return R.string.owner_orders_empty_new_title;
        }
    }

    @StringRes
    private static int emptyBody(OrderQueue.Segment segment) {
        switch (segment) {
            case ACTIVE:
                return R.string.owner_orders_empty_active_body;
            case DONE:
                return R.string.owner_orders_empty_done_body;
            case NEW:
            default:
                return R.string.owner_orders_empty_new_body;
        }
    }
}
