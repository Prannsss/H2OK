package com.h2ok.prannsss.app.ui.buyer.orders;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.h2ok.prannsss.app.databinding.FragmentBuyerOrdersBinding;
import com.h2ok.prannsss.app.ui.motion.ListMotion;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.Objects;

/** Renders {@link OrdersViewModel} into the Orders layout and forwards taps to a {@link Host}. */
public final class OrdersScreen {

    /** What a tap on the Orders tab leads to. */
    public interface Host {
        /**
         * Opens the tracking screen of an order.
         *
         * @param orderId the order id
         */
        void openTracking(@NonNull String orderId);

        /**
         * Starts a new order pre-filled from a past order, for review.
         *
         * @param orderId the id of the order to repeat
         */
        void openReorder(@NonNull String orderId);
    }

    private final FragmentBuyerOrdersBinding binding;
    private final OrdersViewModel viewModel;
    private final OrdersAdapter adapter;

    private ListMotion listMotion;

    private OrdersScreen(FragmentBuyerOrdersBinding binding, OrdersViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.adapter = new OrdersAdapter(order -> host.openTracking(order.getId()),
                order -> host.openReorder(order.getId()));
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host receives the taps
     */
    public static void bind(@NonNull FragmentBuyerOrdersBinding binding,
            @NonNull OrdersViewModel viewModel, @NonNull LifecycleOwner owner, @NonNull Host host) {
        OrdersScreen screen = new OrdersScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.buyerOrdersList.setLayoutManager(new LinearLayoutManager(binding.getRoot().getContext()));
        binding.buyerOrdersList.setAdapter(adapter);
        listMotion = ListMotion.attach(binding.buyerOrdersList, owner);
        binding.buyerOrdersRetry.setOnClickListener(v -> viewModel.retry());
        viewModel.getState().observe(owner, this::render);
    }

    private void render(UiState<OrdersList> state) {
        boolean loaded = state.getStatus() == UiState.Status.SUCCESS && state.getData() != null;
        binding.buyerOrdersList.setVisibility(loaded ? View.VISIBLE : View.GONE);
        binding.buyerOrdersLoading.setVisibility(
                state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        boolean failed = state.getStatus() == UiState.Status.ERROR;
        binding.buyerOrdersError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (failed) {
            binding.buyerOrdersErrorText.setText(ErrorMessages.messageFor(
                    Objects.requireNonNull(state.getError(), "error")));
        }
        if (loaded) {
            adapter.submit(state.getData());
            listMotion.onSubmitted();
        }
    }
}
