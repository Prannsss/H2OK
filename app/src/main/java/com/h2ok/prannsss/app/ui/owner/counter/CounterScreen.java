package com.h2ok.prannsss.app.ui.owner.counter;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.GridLayoutManager;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentCounterBinding;
import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

import java.util.List;
import java.util.Objects;

/**
 * Renders {@link CounterViewModel} into the counter layout and forwards the owner's taps to it.
 * The fragment supplies a {@link Host} for what needs a window.
 */
public final class CounterScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Shows a short message, for example in a Snackbar.
         *
         * @param messageRes the message
         */
        void showMessage(@StringRes int messageRes);

        /** Opens the payment sheet for the cart. */
        void openPayment();

        /** Opens Today's sales. */
        void openTodaySales();
    }

    private static final int GRID_SPAN = 2;

    private final FragmentCounterBinding binding;
    private final CounterViewModel viewModel;
    private final Host host;
    private final Context context;
    private final ProductTileAdapter adapter;
    private List<CounterTile> tiles = List.of();
    private CartSummary cart = CartSummary.empty();

    private CounterScreen(FragmentCounterBinding binding, CounterViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
        this.adapter = new ProductTileAdapter(new ProductTileAdapter.Listener() {
            @Override
            public void onAdd(@NonNull CounterTile tile) {
                viewModel.add(tile.getLine());
            }

            @Override
            public void onRemoveOne(@NonNull CounterTile tile) {
                viewModel.decrement(tile.getLine());
            }

            @Override
            public void onRemoveAll(@NonNull CounterTile tile) {
                viewModel.remove(tile.getLine());
            }
        });
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentCounterBinding binding,
            @NonNull CounterViewModel viewModel, @NonNull LifecycleOwner owner, @NonNull Host host) {
        CounterScreen screen = new CounterScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.counterGrid.setLayoutManager(new GridLayoutManager(context, GRID_SPAN));
        binding.counterGrid.setAdapter(adapter);
        binding.counterToolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.counterTodayAction) {
                host.openTodaySales();
                return true;
            }
            return false;
        });
        binding.counterRetry.setOnClickListener(v -> viewModel.retry());
        binding.counterCart.setListener(new CartPanelView.Listener() {
            @Override
            public void onIncrease(@NonNull CartLine line) {
                viewModel.add(line);
            }

            @Override
            public void onDecrease(@NonNull CartLine line) {
                viewModel.decrement(line);
            }

            @Override
            public void onClear() {
                askToClear();
            }

            @Override
            public void onCharge() {
                host.openPayment();
            }
        });
        viewModel.getTiles().observe(owner, this::renderTiles);
        viewModel.getCart().observe(owner, this::renderCart);
        viewModel.getMessages().observe(owner, event -> {
            CounterMessage message = event.consume();
            if (message != null) {
                host.showMessage(CounterTexts.counterMessage(message));
            }
        });
    }

    private void askToClear() {
        if (cart.isEmpty()) {
            return;
        }
        ConfirmDialog.with(context)
                .action(R.string.counter_clear_action)
                .message(R.string.counter_clear_message, cart.getItemCount())
                .confirmLabel(R.string.counter_clear_confirm)
                .destructive(true)
                .onConfirm(viewModel::clear)
                .show();
    }

    private void renderTiles(UiState<List<CounterTile>> state) {
        List<CounterTile> data = state.getData();
        boolean loading = state.isLoading();
        boolean failed = state.getError() != null;
        boolean empty = !loading && !failed && (data == null || data.isEmpty());
        binding.counterLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.counterError.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.counterEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.counterGrid.setVisibility(loading || failed || empty ? View.GONE : View.VISIBLE);
        if (state.getError() != null) {
            binding.counterErrorText.setText(ErrorMessages.messageFor(state.getError()));
        }
        tiles = data == null || failed ? List.of() : data;
        adapter.submit(tiles, cart);
    }

    private void renderCart(CartSummary summary) {
        cart = summary;
        binding.counterCart.setSummary(summary);
        adapter.submit(tiles, summary);
    }
}
