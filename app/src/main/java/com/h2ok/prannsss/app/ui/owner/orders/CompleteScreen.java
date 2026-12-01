package com.h2ok.prannsss.app.ui.owner.orders;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.SheetCompleteOrderBinding;
import com.h2ok.prannsss.app.domain.CreditCheck;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;
import com.h2ok.prannsss.app.ui.components.StatusChip;

import java.util.List;
import java.util.Objects;

/**
 * Renders {@link CompleteViewModel} into the Complete sheet: the total and payment, the cash
 * helper with chips and change, the utang check, or the demo "already paid" note. Completing asks
 * "Are you sure?" first. The sheet supplies a {@link Host}.
 */
public final class CompleteScreen {

    /** What the screen needs from the sheet it lives in. */
    public interface Host {
        /** Closes the sheet, asking first when it holds unsaved changes. */
        void requestClose();

        /**
         * Reports how completing ended.
         *
         * @param notice the message
         */
        void onOutcome(@NonNull OrderNotice notice);
    }

    private final SheetCompleteOrderBinding binding;
    private final CompleteViewModel viewModel;
    private final Host host;
    private final Context context;
    @Nullable
    private CompleteState latest;
    private long chipsTotal = -1L;
    private boolean rendering;

    private CompleteScreen(SheetCompleteOrderBinding binding, CompleteViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the sheet
     */
    public static void bind(@NonNull SheetCompleteOrderBinding binding,
            @NonNull CompleteViewModel viewModel, @NonNull LifecycleOwner owner, @NonNull Host host) {
        CompleteScreen screen = new CompleteScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.completeCancel.setOnClickListener(v -> host.requestClose());
        binding.completeConfirm.setOnClickListener(v -> askToComplete());
        binding.completeCollectCashInstead.setOnClickListener(v -> viewModel.collectCashInstead());
        binding.completeChargeUtangInstead.setOnClickListener(v -> viewModel.chargeToUtangInstead());
        binding.completeCashLayout.setOnAmountChangedListener(centavos -> {
            if (!rendering) {
                viewModel.setCashText(centavos == null ? "" : PesoFormatter.formatPlain(centavos));
            }
        });
        viewModel.getState().observe(owner, this::render);
        viewModel.getSaving().observe(owner, this::renderSaving);
        viewModel.getOutcomes().observe(owner, event -> {
            OrderNotice notice = event.consume();
            if (notice != null) {
                host.onOutcome(notice);
            }
        });
    }

    private void render(UiState<CompleteState> state) {
        boolean loaded = state.getStatus() == UiState.Status.SUCCESS && state.getData() != null;
        binding.completeLoading.setVisibility(
                state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.completeContent.setVisibility(loaded ? View.VISIBLE : View.GONE);
        boolean failed = state.getStatus() == UiState.Status.ERROR;
        binding.completeError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (failed) {
            binding.completeError.setText(ErrorMessages.messageFor(
                    Objects.requireNonNull(state.getError(), "error")));
        }
        if (!loaded) {
            latest = null;
            updateConfirm();
            return;
        }
        CompleteState shown = Objects.requireNonNull(state.getData());
        latest = shown;
        rendering = true;
        try {
            renderHeader(shown);
            binding.completeCashSection.setVisibility(
                    shown.getMode() == CompleteState.Mode.CASH ? View.VISIBLE : View.GONE);
            binding.completeDemoSection.setVisibility(
                    shown.getMode() == CompleteState.Mode.ALREADY_PAID ? View.VISIBLE : View.GONE);
            binding.completeUtangSection.setVisibility(
                    shown.getMode() == CompleteState.Mode.UTANG ? View.VISIBLE : View.GONE);
            switch (shown.getMode()) {
                case CASH:
                    renderCash(shown);
                    break;
                case UTANG:
                    renderUtang(shown);
                    break;
                default:
                    binding.completeDemoText.setText(R.string.owner_orders_complete_already_paid);
                    break;
            }
            binding.completeConfirm.setText(confirmLabel(shown));
        } finally {
            rendering = false;
        }
        updateConfirm();
    }

    private void renderHeader(CompleteState shown) {
        Order order = shown.getOrder();
        binding.completeSubtitle.setText(context.getString(R.string.owner_orders_complete_subtitle,
                order.getNumber().getValue(), shown.getCustomer().getName()));
        binding.completeTotal.setAmount(shown.getTotalCentavos());
        PaymentMethod shownMethod = order.getPaymentMethod().isDemo() ? order.getPaymentMethod()
                : shown.getMode() == CompleteState.Mode.CASH ? PaymentMethod.CASH : PaymentMethod.UTANG;
        int statusText = order.getPaymentMethod().isDemo() ? R.string.owner_orders_pay_paid
                : R.string.owner_orders_pay_unpaid;
        binding.completePaymentChip.setText(context.getString(R.string.owner_orders_pay_chip,
                context.getString(OwnerOrderTexts.paymentMethodLabel(shownMethod)),
                context.getString(statusText)));
        binding.completePaymentChip.setTone(order.getPaymentMethod().isDemo()
                ? StatusChip.Tone.SUCCESS : StatusChip.Tone.NEUTRAL);
    }

    private void renderCash(CompleteState shown) {
        long total = shown.getTotalCentavos();
        binding.completeCollectText.setText(context.getString(R.string.owner_orders_complete_collect,
                PesoFormatter.format(total)));
        // The field adds commas as you type, so compare amounts, not text.
        Long shownCash = shown.getCashCentavos();
        if (!Objects.equals(binding.completeCashLayout.getCentavosOrNull(), shownCash)) {
            if (shownCash == null) {
                binding.completeCashLayout.clear();
            } else {
                binding.completeCashLayout.setCentavos(shownCash);
            }
        }
        boolean invalid = !shown.getCashText().trim().isEmpty() && shown.getCashCentavos() == null;
        binding.completeCashLayout.setError(invalid ? context.getString(R.string.counter_cash_invalid) : null);
        if (chipsTotal != total) {
            chipsTotal = total;
            buildChips(shown.getQuickAmounts());
        }
        binding.completeChargeUtangInstead.setVisibility(
                shown.isSwitchedToCash() ? View.VISIBLE : View.GONE);
        binding.completeChangeCard.setVisibility(shown.getCashCentavos() == null ? View.GONE : View.VISIBLE);
        if (shown.getCashCentavos() == null) {
            return;
        }
        if (shown.getShortfallCentavos() > 0L) {
            binding.completeChangeValue.setText(context.getString(R.string.counter_cash_short,
                    PesoFormatter.format(shown.getShortfallCentavos())));
            binding.completeChangeValue.setTextAppearance(R.style.TextAppearance_H2OK_TitleLarge_Emphasized);
            binding.completeChangeValue.setTextColor(
                    MaterialColors.getColor(binding.getRoot(), androidx.appcompat.R.attr.colorError));
        } else {
            binding.completeChangeValue.setText(PesoFormatter.format(shown.getChangeCentavos()));
            binding.completeChangeValue.setTextAppearance(R.style.TextAppearance_H2OK_DisplaySmall_Emphasized);
            binding.completeChangeValue.setTextColor(
                    MaterialColors.getColor(binding.getRoot(), androidx.appcompat.R.attr.colorPrimary));
        }
    }

    private void buildChips(List<Long> amounts) {
        binding.completeQuickChips.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(context);
        for (int i = 0; i < amounts.size(); i++) {
            long amount = amounts.get(i);
            Chip chip = (Chip) inflater.inflate(R.layout.item_cash_chip, binding.completeQuickChips, false);
            String formatted = PesoFormatter.format(amount);
            chip.setText(i == 0 ? context.getString(R.string.counter_cash_exact) : formatted);
            chip.setContentDescription(context.getString(R.string.counter_cash_chip_description, formatted));
            chip.setOnClickListener(v -> viewModel.selectQuickAmount(amount));
            binding.completeQuickChips.addView(chip);
        }
    }

    private void renderUtang(CompleteState shown) {
        Customer customer = shown.getCustomer();
        CreditCheck check = Objects.requireNonNull(shown.getCreditCheck(), "creditCheck");
        binding.completeCustomerName.setText(customer.getName());
        binding.completeCustomerBalance.setText(PesoFormatter.format(customer.getBalanceCentavos()));
        binding.completeCustomerLimit.setText(PesoFormatter.format(check.getLimitCentavos()));
        binding.completeCustomerAfter.setText(PesoFormatter.format(check.getWouldBeBalanceCentavos()));
        binding.completeCustomerAfter.setTextColor(MaterialColors.getColor(binding.getRoot(),
                check.isAllowed() ? com.google.android.material.R.attr.colorOnSurface
                        : androidx.appcompat.R.attr.colorError));
        binding.completeUtangWarning.setVisibility(check.isAllowed() ? View.GONE : View.VISIBLE);
        if (check.getOutcome() == CreditCheck.Outcome.CREDIT_OFF) {
            binding.completeUtangWarningText.setText(context.getString(
                    R.string.owner_orders_complete_credit_off, customer.getName()));
        } else if (check.getOutcome() == CreditCheck.Outcome.OVER_LIMIT) {
            binding.completeUtangWarningText.setText(context.getString(
                    R.string.owner_orders_complete_over_limit, customer.getName(),
                    PesoFormatter.format(check.getOverLimitByCentavos())));
        }
    }

    private String confirmLabel(CompleteState shown) {
        String total = PesoFormatter.format(shown.getTotalCentavos());
        switch (shown.getMode()) {
            case CASH:
                return context.getString(R.string.owner_orders_complete_button_cash, total);
            case UTANG:
                return context.getString(R.string.owner_orders_complete_button_utang, total);
            default:
                return context.getString(R.string.owner_orders_complete_button_demo);
        }
    }

    private void renderSaving(boolean saving) {
        binding.completeSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
        binding.completeCancel.setEnabled(!saving);
        binding.completeCashLayout.setEnabled(!saving);
        binding.completeCollectCashInstead.setEnabled(!saving);
        binding.completeChargeUtangInstead.setEnabled(!saving);
        updateConfirm();
    }

    private void updateConfirm() {
        boolean saving = Boolean.TRUE.equals(viewModel.getSaving().getValue());
        binding.completeConfirm.setEnabled(latest != null && latest.canComplete() && !saving);
    }

    private void askToComplete() {
        CompleteState shown = latest;
        if (shown == null || !shown.canComplete()) {
            return;
        }
        String number = shown.getOrder().getNumber().getValue();
        String total = PesoFormatter.format(shown.getTotalCentavos());
        ConfirmDialog.Builder dialog = ConfirmDialog.with(context)
                .confirmLabel(R.string.owner_orders_complete_confirm);
        switch (shown.getMode()) {
            case CASH:
                dialog.action(R.string.owner_orders_confirm_complete_cash, total, number);
                if (shown.getCashCentavos() != null) {
                    dialog.message(R.string.owner_orders_confirm_complete_cash_change,
                            PesoFormatter.format(shown.getCashCentavos()),
                            PesoFormatter.format(shown.getChangeCentavos()));
                } else {
                    dialog.message(R.string.owner_orders_confirm_complete_cash_message);
                }
                break;
            case UTANG:
                CreditCheck check = Objects.requireNonNull(shown.getCreditCheck());
                dialog.action(R.string.owner_orders_confirm_complete_utang, total,
                        shown.getCustomer().getName())
                        .message(R.string.owner_orders_confirm_complete_utang_message,
                                PesoFormatter.format(shown.getCustomer().getBalanceCentavos()),
                                PesoFormatter.format(check.getWouldBeBalanceCentavos()));
                break;
            default:
                dialog.action(R.string.owner_orders_confirm_complete_demo, number)
                        .message(R.string.owner_orders_confirm_complete_demo_message);
                break;
        }
        dialog.onConfirm(viewModel::complete).show();
    }
}
