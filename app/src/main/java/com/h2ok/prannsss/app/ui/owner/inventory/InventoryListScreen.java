package com.h2ok.prannsss.app.ui.owner.inventory;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentInventoryListBinding;
import com.h2ok.prannsss.app.ui.motion.ListMotion;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.List;
import java.util.Objects;

/**
 * Renders {@link InventoryListViewModel} into the inventory list layout and forwards the owner's
 * actions to it. The fragment supplies a {@link Host} for what needs a window.
 */
public final class InventoryListScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Shows a short message, for example in a Snackbar.
         *
         * @param messageRes the message
         */
        void showMessage(@StringRes int messageRes);

        /**
         * Opens the detail screen of an item.
         *
         * @param item the tapped item
         */
        void openItem(@NonNull InventoryItem item);

        /** Opens the sheet to add a new item. */
        void openAddItem();
    }

    private final FragmentInventoryListBinding binding;
    private final InventoryListViewModel viewModel;
    private final Host host;
    private final Context context;
    private final InventoryRowAdapter adapter;

    private ListMotion listMotion;

    private InventoryListScreen(FragmentInventoryListBinding binding,
            InventoryListViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
        this.adapter = new InventoryRowAdapter(host::openItem);
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentInventoryListBinding binding,
            @NonNull InventoryListViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull Host host) {
        InventoryListScreen screen = new InventoryListScreen(
                Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"),
                Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.inventoryList.setAdapter(adapter);
        listMotion = ListMotion.attach(binding.inventoryList, owner);
        binding.inventoryAddFab.setOnClickListener(v -> host.openAddItem());
        binding.inventoryListRetry.setOnClickListener(v -> viewModel.retry());
        viewModel.getItems().observe(owner, this::renderItems);
        viewModel.getLowCount().observe(owner, binding.inventoryLowBanner::setLowCount);
        viewModel.getLastStockIn().observe(owner, summary -> binding.inventoryLastStockIn.setText(
                summary == null
                        ? context.getString(R.string.inventory_last_stock_in_none)
                        : context.getString(R.string.inventory_last_stock_in,
                                summary.getItemName(),
                                InventoryTexts.age(context, summary.getDaysAgo()))));
        viewModel.getMessages().observe(owner, event -> {
            InventoryMessage message = event.consume();
            if (message != null) {
                host.showMessage(InventoryTexts.message(message));
            }
        });
    }

    private void renderItems(UiState<List<InventoryItem>> state) {
        List<InventoryItem> data = state.getData();
        boolean loading = state.isLoading() && data == null;
        boolean failed = state.getError() != null && (data == null || data.isEmpty());
        boolean empty = !loading && !failed && (data == null || data.isEmpty());
        binding.inventoryListLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.inventoryListError.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.inventoryListEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (state.getError() != null) {
            binding.inventoryListErrorText.setText(ErrorMessages.messageFor(state.getError()));
        }
        adapter.submitList(data == null ? List.of() : data);
        listMotion.onSubmitted();
    }
}
