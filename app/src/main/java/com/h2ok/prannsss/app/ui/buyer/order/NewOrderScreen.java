package com.h2ok.prannsss.app.ui.buyer.order;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentNewOrderBinding;
import com.h2ok.prannsss.app.domain.PriceBreakdown;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.order.ReorderResult;
import com.h2ok.prannsss.app.domain.order.SlotOption;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Renders {@link NewOrderViewModel} into the new-order layout and forwards taps. The three steps
 * are views; this class only shows one of them, keeps the footer in step and asks "Are you sure
 * you want to place this order?" before sending.
 */
public final class NewOrderScreen {

    /** What the screen needs from the fragment it lives in. */
    public interface Host {
        /**
         * Shows a short note.
         *
         * @param messageRes the text
         */
        void showMessage(@StringRes int messageRes);

        /** The buyer asked to add an address; the address form is opened by the fragment. */
        void openAddAddress();

        /**
         * The order was sent.
         *
         * @param order the saved order, with its WR- number
         */
        void onOrderPlaced(@NonNull Order order);

        /**
         * Open the demo pay sheet.
         *
         * @param request the wallet and the amount
         */
        void showDemoPay(@NonNull DemoPayRequest request);

        /** The Back button of the footer was tapped: one step back, or leave from the first step. */
        void onBackRequested();
    }

    private final FragmentNewOrderBinding binding;
    private final NewOrderViewModel viewModel;
    private final Host host;
    private final Context context;
    private OrderStep shownStep;
    private NewOrderState latest;

    private NewOrderScreen(FragmentNewOrderBinding binding, NewOrderViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated screen
     * @param viewModel the state holder, already started
     * @param owner the lifecycle that limits the observers
     * @param host the fragment helper
     */
    public static void bind(@NonNull FragmentNewOrderBinding binding, @NonNull NewOrderViewModel viewModel,
            @NonNull LifecycleOwner owner, @NonNull Host host) {
        NewOrderScreen screen = new NewOrderScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.orderWhat.setListener(new WhatStepView.Listener() {
            @Override
            public void onSizeQuantityChanged(@NonNull String sizeId, int quantity) {
                viewModel.setSizeQuantity(sizeId, quantity);
            }

            @Override
            public void onWaterTypeSelected(@NonNull String typeId) {
                viewModel.selectWaterType(typeId);
            }

            @Override
            public void onAddonQuantityChanged(@NonNull String addonId, int quantity) {
                viewModel.setAddonQuantity(addonId, quantity);
            }
        });
        binding.orderHow.setListener(new HowStepView.Listener() {
            @Override
            public void onFulfilmentSelected(@NonNull Fulfilment fulfilment) {
                viewModel.selectFulfilment(fulfilment);
            }

            @Override
            public void onAddressSelected(@NonNull Address address) {
                viewModel.selectAddress(address);
            }

            @Override
            public void onAddAddressClicked() {
                host.openAddAddress();
            }

            @Override
            public void onDateSelected(@NonNull LocalDate date) {
                viewModel.selectDate(date);
            }

            @Override
            public void onSlotSelected(@NonNull SlotOption slot) {
                viewModel.selectSlot(slot);
            }

            @Override
            public void onBorrowedChanged(int gallons) {
                viewModel.setBorrowedGallons(gallons);
            }
        });
        binding.orderPay.setListener(viewModel::selectPaymentMethod);
        binding.orderBack.setOnClickListener(v -> host.onBackRequested());
        binding.orderNext.setOnClickListener(v -> onNextClicked());
        binding.orderRetry.setOnClickListener(v -> viewModel.retry());
        binding.orderReorderNoteDismiss.setOnClickListener(v -> viewModel.dismissReorderNote());
        viewModel.getState().observe(owner, this::render);
        viewModel.getMessages().observe(owner, event -> {
            NewOrderMessage message = event.consume();
            if (message != null) {
                host.showMessage(messageText(message));
            }
        });
        viewModel.getPlaced().observe(owner, event -> {
            Order order = event.consume();
            if (order != null) {
                host.onOrderPlaced(order);
            }
        });
        viewModel.getDemoPayRequests().observe(owner, event -> {
            DemoPayRequest request = event.consume();
            if (request != null) {
                host.showDemoPay(request);
            }
        });
    }

    @StringRes
    private static int messageText(NewOrderMessage message) {
        switch (message) {
            case NEEDS_INTERNET:
                return R.string.error_needs_internet;
            case SLOT_TAKEN:
                return R.string.order_message_slot_taken;
            case CREDIT_REFUSED:
                return R.string.order_message_credit_refused;
            case ORDER_CHANGED:
                return R.string.order_message_changed;
            case REORDER_UNAVAILABLE:
                return R.string.order_message_reorder_unavailable;
            default:
                return R.string.order_message_failed;
        }
    }

    private void render(NewOrderState state) {
        latest = state;
        boolean loading = state.getStatus() == NewOrderState.Status.LOADING;
        boolean failed = state.getStatus() == NewOrderState.Status.ERROR;
        boolean ready = !loading && !failed;
        binding.orderLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.orderError.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.orderScroll.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.orderFooter.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.orderPlacing.setVisibility(state.isPlacing() ? View.VISIBLE : View.GONE);
        if (failed) {
            binding.orderErrorText.setText(ErrorMessages.messageFor(Objects.requireNonNull(state.getError())));
        }
        if (!ready) {
            return;
        }
        OrderStep step = state.getStep();
        binding.orderStepHeader.setStep(step);
        binding.orderWhat.setVisibility(step == OrderStep.WHAT ? View.VISIBLE : View.GONE);
        binding.orderHow.setVisibility(step == OrderStep.HOW ? View.VISIBLE : View.GONE);
        binding.orderPay.setVisibility(step == OrderStep.PAY ? View.VISIBLE : View.GONE);
        binding.orderWhat.render(state);
        binding.orderHow.render(state);
        binding.orderPay.render(state);
        binding.orderOffline.setVisibility(state.isOnline() ? View.GONE : View.VISIBLE);
        renderReorderNote(state);
        renderFooter(state);
        if (shownStep != step) {
            binding.orderScroll.scrollTo(0, 0);
            shownStep = step;
        }
    }

    private void renderReorderNote(NewOrderState state) {
        if (state.getDropped().isEmpty()) {
            binding.orderReorderNote.setVisibility(View.GONE);
            return;
        }
        StringBuilder lines = new StringBuilder();
        for (ReorderResult.DroppedItem item : state.getDropped()) {
            if (lines.length() > 0) {
                lines.append('\n');
            }
            lines.append(context.getString(item.getReason() == ReorderResult.Reason.NOT_OFFERED
                    ? R.string.order_reorder_line_not_offered : R.string.order_reorder_line_other_water,
                    item.getQuantity(), item.getName()));
        }
        binding.orderReorderNoteText.setText(lines);
        binding.orderReorderNote.setVisibility(View.VISIBLE);
    }

    private void renderFooter(NewOrderState state) {
        boolean pay = state.getStep() == OrderStep.PAY;
        PriceBreakdown quote = state.getQuote();
        if (pay) {
            binding.orderNext.setText(R.string.order_place);
            binding.orderNext.setEnabled(state.canPlace());
        } else {
            binding.orderNext.setText(quote == null ? context.getString(R.string.order_next)
                    : context.getString(R.string.order_next_total,
                            PesoFormatter.format(quote.getTotalCentavos())));
            binding.orderNext.setEnabled(state.canNext() && !state.isPlacing());
        }
        binding.orderBack.setEnabled(!state.isPlacing());
    }

    private void onNextClicked() {
        NewOrderState state = latest;
        if (state == null) {
            return;
        }
        if (state.getStep() == OrderStep.PAY) {
            askToPlace(state);
        } else {
            viewModel.next();
        }
    }

    private void askToPlace(NewOrderState state) {
        PriceBreakdown quote = state.getQuote();
        if (quote == null || !state.canPlace()) {
            return;
        }
        boolean demo = state.getPaymentMethod() == PaymentMethod.GCASH
                || state.getPaymentMethod() == PaymentMethod.MAYA;
        ConfirmDialog.with(context)
                .action(R.string.order_confirm_action, PesoFormatter.format(quote.getTotalCentavos()))
                .message(demo ? R.string.order_confirm_message_demo : R.string.order_confirm_message)
                .confirmLabel(R.string.order_confirm_button)
                .onConfirm(viewModel::confirmPlace)
                .show();
    }
}
