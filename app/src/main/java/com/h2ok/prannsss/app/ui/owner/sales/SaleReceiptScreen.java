package com.h2ok.prannsss.app.ui.owner.sales;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.databinding.FragmentSaleReceiptBinding;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.Objects;

/**
 * Renders {@link SaleReceiptViewModel} into the receipt layout and forwards the owner's actions.
 * The fragment supplies a {@link Host} for what needs a window.
 */
public final class SaleReceiptScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Shows a short message, for example in a Snackbar.
         *
         * @param messageRes the message
         */
        void showMessage(@StringRes int messageRes);

        /**
         * Shares the receipt as an image.
         *
         * @param receipt the receipt to share
         */
        void share(@NonNull ReceiptModel receipt);

        /** Goes back to the counter for the next sale. */
        void startNewSale();

        /** Opens the void sheet. */
        void openVoid();
    }

    private final FragmentSaleReceiptBinding binding;
    private final SaleReceiptViewModel viewModel;
    private final Host host;
    private ReceiptModel shown;

    private SaleReceiptScreen(FragmentSaleReceiptBinding binding, SaleReceiptViewModel viewModel,
            Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentSaleReceiptBinding binding,
            @NonNull SaleReceiptViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull Host host) {
        SaleReceiptScreen screen = new SaleReceiptScreen(
                Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"),
                Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.saleReceiptShare.setOnClickListener(v -> {
            if (shown != null) {
                host.share(shown);
            }
        });
        binding.saleReceiptNewSale.setOnClickListener(v -> host.startNewSale());
        binding.saleReceiptVoid.setOnClickListener(v -> host.openVoid());
        binding.saleReceiptRetry.setOnClickListener(v -> viewModel.retry());
        viewModel.getReceipt().observe(owner, this::render);
        viewModel.getMessages().observe(owner, event -> {
            SalesMessage message = event.consume();
            if (message != null) {
                host.showMessage(SalesTexts.message(message));
            }
        });
    }

    private void render(UiState<ReceiptModel> state) {
        ReceiptModel receipt = state.getData();
        boolean showReceipt = receipt != null && state.getStatus() == UiState.Status.SUCCESS;
        binding.saleReceiptLoading.setVisibility(
                state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.saleReceiptError.setVisibility(
                state.getStatus() == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        binding.saleReceiptCard.setVisibility(showReceipt ? View.VISIBLE : View.INVISIBLE);
        binding.saleReceiptActions.setVisibility(showReceipt ? View.VISIBLE : View.GONE);
        if (state.getStatus() == UiState.Status.ERROR) {
            binding.saleReceiptErrorText.setText(errorText(state.getError()));
            shown = null;
            return;
        }
        if (!showReceipt) {
            shown = null;
            return;
        }
        shown = receipt;
        binding.saleReceiptView.bind(receipt);
        boolean fromCounter = viewModel.isFromCounter();
        binding.saleReceiptNewSale.setVisibility(fromCounter ? View.VISIBLE : View.GONE);
        binding.saleReceiptVoid.setVisibility(
                !fromCounter && receipt.isVoidable() ? View.VISIBLE : View.GONE);
    }

    @StringRes
    private static int errorText(AppError error) {
        if (error != null && error.getKind() == AppError.Kind.NOT_FOUND) {
            return R.string.sales_receipt_not_found;
        }
        return error == null ? R.string.error_generic : ErrorMessages.messageFor(error);
    }
}
