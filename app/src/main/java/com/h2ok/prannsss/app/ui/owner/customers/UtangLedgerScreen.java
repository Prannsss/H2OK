package com.h2ok.prannsss.app.ui.owner.customers;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentUtangLedgerBinding;
import com.h2ok.prannsss.app.ui.motion.ListMotion;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.List;
import java.util.Objects;

/** Renders {@link UtangLedgerViewModel} into the Utang ledger layout. */
public final class UtangLedgerScreen {

    /** What the screen needs from the window it lives in. */
    @FunctionalInterface
    public interface Host {
        /**
         * Opens a customer's profile.
         *
         * @param customerId the id of the tapped customer
         */
        void openProfile(@NonNull String customerId);
    }

    private final FragmentUtangLedgerBinding binding;
    private final Context context;
    private final UtangRowAdapter adapter;

    private ListMotion listMotion;

    private UtangLedgerScreen(FragmentUtangLedgerBinding binding, UtangLedgerViewModel viewModel,
            Host host) {
        this.binding = binding;
        this.context = binding.getRoot().getContext();
        this.adapter = new UtangRowAdapter(row -> host.openProfile(row.getId()), viewModel::now);
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentUtangLedgerBinding binding,
            @NonNull UtangLedgerViewModel viewModel, @NonNull LifecycleOwner owner, @NonNull Host host) {
        UtangLedgerScreen screen = new UtangLedgerScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(viewModel, Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(UtangLedgerViewModel viewModel, LifecycleOwner owner) {
        binding.utangLedgerList.setAdapter(adapter);
        listMotion = ListMotion.attach(binding.utangLedgerList, owner);
        binding.utangLedgerRetry.setOnClickListener(v -> viewModel.retry());
        viewModel.getContent().observe(owner, this::render);
    }

    private void render(UiState<CustomersContent> state) {
        CustomersContent data = state.getData();
        boolean loading = state.isLoading() && data == null;
        boolean failed = state.getError() != null && data == null;
        binding.utangLedgerLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.utangLedgerError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (state.getError() != null) {
            binding.utangLedgerErrorText.setText(ErrorMessages.messageFor(state.getError()));
        }
        binding.utangLedgerSummary.setVisibility(data == null ? View.GONE : View.VISIBLE);
        binding.utangLedgerEmpty.setVisibility(data != null && data.getRows().isEmpty()
                ? View.VISIBLE : View.GONE);
        if (data == null) {
            adapter.submitList(List.of());
            listMotion.onSubmitted();
            return;
        }
        String total = PesoFormatter.format(data.getTotalUtangCentavos());
        String from = context.getResources().getQuantityString(R.plurals.customers_total_from,
                data.getOwingCount(), data.getOwingCount());
        binding.utangLedgerTotal.setText(total);
        binding.utangLedgerCount.setText(from);
        binding.utangLedgerSummary.setContentDescription(context.getString(
                R.string.customers_total_description, total, from));
        adapter.submitList(data.getRows());
        listMotion.onSubmitted();
    }
}
