package com.h2ok.prannsss.app.ui.owner.counter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.SheetPaymentBinding;
import com.h2ok.prannsss.app.domain.CreditCheck;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.ui.components.AmountField;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

import java.util.List;
import java.util.Objects;

/**
 * Renders {@link PaymentViewModel} into the payment sheet layout: the method buttons, the cash
 * field with quick chips and change, the demo note and the utang customer card. Charging asks
 * "Are you sure you want to charge ...?" first.
 */
public final class PaymentScreen {

    /** What the screen needs from the sheet it lives in. */
    public interface Host {
        /** Opens the customer picker. */
        void chooseCustomer();

        /** Closes the sheet, asking before throwing away what was entered. */
        void requestClose();

        /**
         * The sale was saved.
         *
         * @param order the saved order
         */
        void onSaleCompleted(@NonNull Order order);
    }

    private final SheetPaymentBinding binding;
    private final PaymentViewModel viewModel;
    private final Host host;
    private final Context context;
    private boolean rendering;
    private long chipsTotal = -1L;
    private PaymentState latest;

    private PaymentScreen(SheetPaymentBinding binding, PaymentViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated sheet
     * @param viewModel the state holder, already started
     * @param owner the lifecycle that limits the observers
     * @param host the sheet helper
     */
    public static void bind(@NonNull SheetPaymentBinding binding, @NonNull PaymentViewModel viewModel,
            @NonNull LifecycleOwner owner, @NonNull Host host) {
        PaymentScreen screen = new PaymentScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.paymentMethodGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked && !rendering) {
                viewModel.selectMethod(methodFor(checkedId));
            }
        });
        binding.paymentCashLayout.setOnAmountChangedListener(centavos -> {
            if (!rendering) {
                viewModel.setCashAmount(centavos);
            }
        });
        binding.paymentBorrowStepper.setOnValueChangeListener((stepper, value) -> {
            if (!rendering && !viewModel.setBorrowedGallons(value)) {
                host.chooseCustomer();
            }
        });
        binding.paymentBorrowChangeCustomer.setOnClickListener(v -> host.chooseCustomer());
        binding.paymentPickCustomer.setOnClickListener(v -> host.chooseCustomer());
        binding.paymentChangeCustomer.setOnClickListener(v -> host.chooseCustomer());
        binding.paymentCancel.setOnClickListener(v -> host.requestClose());
        binding.paymentCharge.setOnClickListener(v -> askToCharge());
        viewModel.getState().observe(owner, this::render);
        viewModel.getCharging().observe(owner, this::renderCharging);
        viewModel.getFailures().observe(owner, event -> {
            SaleMessage message = event.consume();
            if (message != null) {
                Snackbar.make(binding.getRoot(), CounterTexts.saleMessage(message),
                        Snackbar.LENGTH_LONG).show();
            }
        });
        viewModel.getCompleted().observe(owner, event -> {
            Order order = event.consume();
            if (order != null) {
                host.onSaleCompleted(order);
            }
        });
    }

    private static PaymentMethod methodFor(int buttonId) {
        if (buttonId == R.id.paymentMethodGcash) {
            return PaymentMethod.GCASH;
        } else if (buttonId == R.id.paymentMethodMaya) {
            return PaymentMethod.MAYA;
        } else if (buttonId == R.id.paymentMethodUtang) {
            return PaymentMethod.UTANG;
        }
        return PaymentMethod.CASH;
    }

    private static int buttonFor(PaymentMethod method) {
        switch (method) {
            case GCASH:
                return R.id.paymentMethodGcash;
            case MAYA:
                return R.id.paymentMethodMaya;
            case UTANG:
                return R.id.paymentMethodUtang;
            default:
                return R.id.paymentMethodCash;
        }
    }

    private void render(PaymentState state) {
        latest = state;
        rendering = true;
        try {
            binding.paymentTotal.setAmount(state.getTotalCentavos());
            binding.paymentMethodGroup.check(buttonFor(state.getMethod()));
            PaymentMethod method = state.getMethod();
            binding.paymentCashSection.setVisibility(method == PaymentMethod.CASH ? View.VISIBLE : View.GONE);
            binding.paymentDemoSection.setVisibility(method.isDemo() ? View.VISIBLE : View.GONE);
            binding.paymentUtangSection.setVisibility(method == PaymentMethod.UTANG ? View.VISIBLE : View.GONE);
            renderCash(state);
            renderUtang(state);
            renderBorrow(state);
            binding.paymentCharge.setText(context.getString(R.string.counter_charge_amount,
                    PesoFormatter.format(state.getTotalCentavos())));
            updateChargeEnabled();
        } finally {
            rendering = false;
        }
    }

    private void renderCash(PaymentState state) {
        Long typed = binding.paymentCashLayout.getCentavosOrNull();
        if (!Objects.equals(typed, state.getCashCentavos())) {
            Long cash = state.getCashCentavos();
            if (cash == null) {
                binding.paymentCashLayout.clear();
            } else if (cash <= AmountField.MAX_CENTAVOS) {
                binding.paymentCashLayout.setCentavos(cash);
            }
        }
        if (chipsTotal != state.getTotalCentavos()) {
            chipsTotal = state.getTotalCentavos();
            buildChips(state.getQuickAmounts());
        }
        int primary = MaterialColors.getColor(binding.getRoot(), androidx.appcompat.R.attr.colorPrimary);
        int error = MaterialColors.getColor(binding.getRoot(), androidx.appcompat.R.attr.colorError);
        int variant = MaterialColors.getColor(binding.getRoot(),
                com.google.android.material.R.attr.colorOnSurfaceVariant);
        if (state.getCashCentavos() == null) {
            binding.paymentChangeLabel.setText(R.string.counter_cash_change_label);
            binding.paymentChangeLabel.setTextColor(variant);
            binding.paymentChangeValue.setText(R.string.counter_cash_enter);
            binding.paymentChangeValue.setTextAppearance(R.style.TextAppearance_H2OK_BodyLarge);
            binding.paymentChangeValue.setTextColor(variant);
        } else if (state.isCashEnough()) {
            binding.paymentChangeLabel.setText(R.string.counter_cash_change_label);
            binding.paymentChangeLabel.setTextColor(variant);
            binding.paymentChangeValue.setText(PesoFormatter.format(state.getChangeCentavos()));
            binding.paymentChangeValue.setTextAppearance(R.style.TextAppearance_H2OK_DisplaySmall_Emphasized);
            binding.paymentChangeValue.setTextColor(primary);
        } else {
            binding.paymentChangeLabel.setText(R.string.counter_cash_change_label);
            binding.paymentChangeLabel.setTextColor(variant);
            binding.paymentChangeValue.setText(context.getString(R.string.counter_cash_short,
                    PesoFormatter.format(state.getShortfallCentavos())));
            binding.paymentChangeValue.setTextAppearance(R.style.TextAppearance_H2OK_TitleLarge_Emphasized);
            binding.paymentChangeValue.setTextColor(error);
        }
    }

    private void buildChips(List<Long> amounts) {
        binding.paymentQuickChips.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(context);
        for (int i = 0; i < amounts.size(); i++) {
            long amount = amounts.get(i);
            Chip chip = (Chip) inflater.inflate(R.layout.item_cash_chip, binding.paymentQuickChips, false);
            String formatted = PesoFormatter.format(amount);
            chip.setText(i == 0 ? context.getString(R.string.counter_cash_exact) : formatted);
            chip.setContentDescription(context.getString(R.string.counter_cash_chip_description, formatted));
            chip.setOnClickListener(v -> viewModel.selectQuickAmount(amount));
            binding.paymentQuickChips.addView(chip);
        }
    }

    private void renderUtang(PaymentState state) {
        Customer customer = state.getCustomer();
        CreditCheck check = state.getCreditCheck();
        boolean has = customer != null && check != null;
        binding.paymentPickCustomer.setVisibility(has ? View.GONE : View.VISIBLE);
        binding.paymentCustomerCard.setVisibility(has ? View.VISIBLE : View.GONE);
        binding.paymentUtangWarning.setVisibility(has && !check.isAllowed() ? View.VISIBLE : View.GONE);
        if (!has) {
            return;
        }
        binding.paymentCustomerName.setText(customer.getName());
        binding.paymentCustomerMobile.setText(customer.getMobile() == null
                ? "" : customer.getMobile().display());
        binding.paymentCustomerMobile.setVisibility(customer.getMobile() == null ? View.GONE : View.VISIBLE);
        binding.paymentCustomerBalance.setText(PesoFormatter.format(customer.getBalanceCentavos()));
        binding.paymentCustomerLimit.setText(PesoFormatter.format(check.getLimitCentavos()));
        binding.paymentCustomerWouldBe.setText(PesoFormatter.format(check.getWouldBeBalanceCentavos()));
        binding.paymentCustomerWouldBe.setTextColor(MaterialColors.getColor(binding.getRoot(),
                check.isAllowed() ? com.google.android.material.R.attr.colorOnSurface
                        : androidx.appcompat.R.attr.colorError));
        if (check.getOutcome() == CreditCheck.Outcome.CREDIT_OFF) {
            binding.paymentUtangWarningText.setText(context.getString(R.string.counter_utang_credit_off,
                    customer.getName()));
        } else if (check.getOutcome() == CreditCheck.Outcome.OVER_LIMIT) {
            binding.paymentUtangWarningText.setText(context.getString(R.string.counter_utang_over_limit,
                    customer.getName(), PesoFormatter.format(check.getOverLimitByCentavos())));
        }
    }

    private void renderBorrow(PaymentState state) {
        int max = state.getMaxBorrowedGallons();
        binding.paymentBorrowSection.setVisibility(max > 0 ? View.VISIBLE : View.GONE);
        binding.paymentBorrowStepper.setMaxValue(max);
        binding.paymentBorrowStepper.setValue(state.getBorrowedGallons());
        int gallons = state.getBorrowedGallons();
        Customer customer = state.getCustomer();
        boolean borrowing = gallons > 0 && customer != null;
        binding.paymentBorrowDetails.setVisibility(borrowing ? View.VISIBLE : View.GONE);
        if (!borrowing) {
            return;
        }
        binding.paymentBorrowCustomer.setText(context.getString(R.string.counter_borrow_customer,
                customer.getName()));
        binding.paymentBorrowDepositLine.setText(context.getString(R.string.counter_borrow_deposit_line,
                PesoFormatter.format(state.getDepositPerGallonCentavos()), gallons));
        binding.paymentBorrowDepositValue.setText(context.getString(R.string.counter_borrow_deposit_value,
                PesoFormatter.format(state.getDepositCentavos())));
        binding.paymentBorrowNewTotal.setText(PesoFormatter.format(state.getTotalCentavos()));
    }

    private void renderCharging(boolean charging) {
        binding.paymentSaving.setVisibility(charging ? View.VISIBLE : View.GONE);
        binding.paymentCancel.setEnabled(!charging);
        binding.paymentPickCustomer.setEnabled(!charging);
        binding.paymentChangeCustomer.setEnabled(!charging);
        binding.paymentCashLayout.setEnabled(!charging);
        binding.paymentBorrowStepper.setEnabled(!charging);
        binding.paymentBorrowChangeCustomer.setEnabled(!charging);
        for (int i = 0; i < binding.paymentMethodGroup.getChildCount(); i++) {
            binding.paymentMethodGroup.getChildAt(i).setEnabled(!charging);
        }
        updateChargeEnabled();
    }

    private void updateChargeEnabled() {
        boolean charging = Boolean.TRUE.equals(viewModel.getCharging().getValue());
        binding.paymentCharge.setEnabled(latest != null && latest.canCharge() && !charging);
    }

    private void askToCharge() {
        PaymentState state = latest;
        if (state == null || !state.canCharge()) {
            return;
        }
        String total = PesoFormatter.format(state.getTotalCentavos());
        ConfirmDialog.Builder dialog = ConfirmDialog.with(context)
                .confirmLabel(R.string.counter_charge_action)
                .onConfirm(viewModel::charge);
        String message;
        switch (state.getMethod()) {
            case CASH:
                dialog.action(R.string.counter_confirm_cash, total);
                message = context.getString(R.string.counter_confirm_cash_message,
                        PesoFormatter.format(Objects.requireNonNull(state.getCashCentavos())),
                        PesoFormatter.format(state.getChangeCentavos()));
                break;
            case GCASH:
                dialog.action(R.string.counter_confirm_gcash, total);
                message = context.getString(R.string.counter_confirm_demo_message);
                break;
            case MAYA:
                dialog.action(R.string.counter_confirm_maya, total);
                message = context.getString(R.string.counter_confirm_demo_message);
                break;
            case UTANG:
                Customer customer = Objects.requireNonNull(state.getCustomer());
                CreditCheck check = Objects.requireNonNull(state.getCreditCheck());
                dialog.action(R.string.counter_confirm_utang, total, customer.getName());
                message = context.getString(R.string.counter_confirm_utang_message,
                        PesoFormatter.format(customer.getBalanceCentavos()),
                        PesoFormatter.format(check.getWouldBeBalanceCentavos()));
                break;
            default:
                throw new IllegalStateException("Unknown method " + state.getMethod());
        }
        if (state.getBorrowedGallons() > 0) {
            message = message + " " + context.getResources().getQuantityString(
                    R.plurals.counter_confirm_borrow_message, state.getBorrowedGallons(),
                    PesoFormatter.format(state.getDepositCentavos()), state.getBorrowedGallons());
        }
        dialog.message(message).show();
    }
}
