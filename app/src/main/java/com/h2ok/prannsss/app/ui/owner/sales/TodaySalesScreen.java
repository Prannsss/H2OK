package com.h2ok.prannsss.app.ui.owner.sales;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.h2ok.prannsss.app.databinding.FragmentTodaySalesBinding;
import com.h2ok.prannsss.app.ui.motion.ListMotion;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.Objects;

/**
 * Renders {@link TodaySalesViewModel} into the today's sales layout. The fragment supplies a
 * {@link Host} for navigation.
 */
public final class TodaySalesScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Opens the receipt of a sale.
         *
         * @param orderId the id of the tapped sale
         */
        void openReceipt(@NonNull String orderId);
    }

    private final FragmentTodaySalesBinding binding;
    private final TodaySalesViewModel viewModel;
    private final TodaySalesAdapter adapter;

    private ListMotion listMotion;

    private TodaySalesScreen(FragmentTodaySalesBinding binding, TodaySalesViewModel viewModel,
            Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.adapter = new TodaySalesAdapter(SalesFormats.ZONE,
                row -> host.openReceipt(row.getOrderId()));
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentTodaySalesBinding binding,
            @NonNull TodaySalesViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull Host host) {
        TodaySalesScreen screen = new TodaySalesScreen(
                Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"),
                Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.todaySalesList.setLayoutManager(
                new LinearLayoutManager(binding.getRoot().getContext()));
        binding.todaySalesList.setAdapter(adapter);
        listMotion = ListMotion.attach(binding.todaySalesList, owner);
        binding.todaySalesRetry.setOnClickListener(v -> viewModel.retry());
        viewModel.getState().observe(owner, this::render);
    }

    private void render(UiState<TodaySales> state) {
        UiState.Status status = state.getStatus();
        binding.todaySalesLoading.setVisibility(
                status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.todaySalesError.setVisibility(
                status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        boolean success = status == UiState.Status.SUCCESS && state.getData() != null;
        binding.todaySalesList.setVisibility(success ? View.VISIBLE : View.GONE);
        if (success) {
            adapter.submit(state.getData());
            listMotion.onSubmitted();
        }
    }
}
