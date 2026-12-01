package com.h2ok.prannsss.app.ui.buyer.credit;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentBuyerCreditHistoryBinding;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.List;
import java.util.Objects;

/**
 * Renders {@link CreditHistoryViewModel} into the history layout: a summary card and the utang and
 * gallons lists. Read-only, so there are no listeners. Shared by the screen and the previews.
 */
public final class CreditHistoryScreen {

    private final FragmentBuyerCreditHistoryBinding binding;
    private final Context context;
    private final HistoryRowAdapter utangAdapter = new HistoryRowAdapter();
    private final HistoryRowAdapter gallonsAdapter = new HistoryRowAdapter();
    private UiState<List<HistoryRow>> utangState;
    private UiState<List<HistoryRow>> gallonsState;

    private CreditHistoryScreen(FragmentBuyerCreditHistoryBinding binding) {
        this.binding = binding;
        this.context = binding.getRoot().getContext();
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated history layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     */
    public static void bind(@NonNull FragmentBuyerCreditHistoryBinding binding,
            @NonNull CreditHistoryViewModel viewModel, @NonNull LifecycleOwner owner) {
        CreditHistoryScreen screen = new CreditHistoryScreen(
                Objects.requireNonNull(binding, "binding"));
        binding.creditHistoryUtangList.setAdapter(screen.utangAdapter);
        binding.creditHistoryGallonsList.setAdapter(screen.gallonsAdapter);
        binding.creditHistoryUtangList.setItemAnimator(null);
        binding.creditHistoryGallonsList.setItemAnimator(null);
        Objects.requireNonNull(viewModel, "viewModel").getSummary().observe(
                Objects.requireNonNull(owner, "owner"), screen::renderSummary);
        viewModel.getUtang().observe(owner, state -> {
            screen.utangState = state;
            screen.renderLists();
        });
        viewModel.getGallons().observe(owner, state -> {
            screen.gallonsState = state;
            screen.renderLists();
        });
    }

    private void renderSummary(BuyerCreditSummary summary) {
        binding.creditHistorySummary.setVisibility(summary == null ? View.GONE : View.VISIBLE);
        if (summary == null) {
            return;
        }
        binding.creditHistoryOwed.setText(context.getString(R.string.buyer_credit_balance_summary_owed,
                PesoFormatter.format(summary.getOwedCentavos())));
        binding.creditHistoryGallons.setText(context.getString(R.string.buyer_credit_gallons_summary_held,
                summary.getGallonsHeld(), PesoFormatter.format(summary.getDepositHeldCentavos())));
    }

    private void renderLists() {
        boolean loading = isLoading(utangState) || isLoading(gallonsState);
        boolean failed = isFailed(utangState) || isFailed(gallonsState);
        binding.creditHistoryLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.creditHistoryError.setVisibility(failed ? View.VISIBLE : View.GONE);
        List<HistoryRow> utang = rowsOf(utangState);
        List<HistoryRow> gallons = rowsOf(gallonsState);
        utangAdapter.submitList(utang);
        gallonsAdapter.submitList(gallons);
        binding.creditHistoryUtangEmpty.setVisibility(
                utangState != null && !loading && !failed && utang.isEmpty() ? View.VISIBLE : View.GONE);
        binding.creditHistoryGallonsEmpty.setVisibility(
                gallonsState != null && !loading && !failed && gallons.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private static boolean isLoading(UiState<List<HistoryRow>> state) {
        return state == null || state.isLoading();
    }

    private static boolean isFailed(UiState<List<HistoryRow>> state) {
        return state != null && state.getError() != null;
    }

    private static List<HistoryRow> rowsOf(UiState<List<HistoryRow>> state) {
        return state == null || state.getData() == null ? List.of() : state.getData();
    }
}
