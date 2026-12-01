package com.h2ok.prannsss.app.ui.buyer.order;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ViewOrderPayBinding;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.ui.components.ChoiceCardView;

import java.util.List;
import java.util.Objects;

/** Step 3 of a new order: how to pay, then the review of the whole order. */
public class PayStepView extends LinearLayout {

    /** Hears which payment method the buyer picked. */
    @FunctionalInterface
    public interface Listener {
        /**
         * A payment method card was tapped.
         *
         * @param method the method
         */
        void onPaymentSelected(@NonNull PaymentMethod method);
    }

    private final ViewOrderPayBinding binding;
    @Nullable
    private Listener listener;

    /**
     * Creates the step.
     *
     * @param context the view context
     */
    public PayStepView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the step from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public PayStepView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        binding = ViewOrderPayBinding.inflate(LayoutInflater.from(context), this);
    }

    /**
     * Sets the listener.
     *
     * @param listener the listener, or null to remove it
     */
    public void setListener(@Nullable Listener listener) {
        this.listener = listener;
    }

    /**
     * Draws step 3 for a state.
     *
     * @param state the screen state
     */
    public void render(@NonNull NewOrderState state) {
        Objects.requireNonNull(state, "state");
        Context context = getContext();
        Fulfilment fulfilment = state.getDraft().getFulfilment();
        List<OrderPayOption> options = state.getPayOptions();
        binding.payOptionList.removeAllViews();
        for (OrderPayOption option : options) {
            ChoiceCardView card = (ChoiceCardView) LayoutInflater.from(context)
                    .inflate(R.layout.item_choice_card, binding.payOptionList, false);
            boolean overLimit = option.getMethod() == PaymentMethod.UTANG && !option.isEnabled();
            card.setContent(context.getString(OrderTexts.paymentName(option.getMethod(), fulfilment)),
                    helpFor(context, option, fulfilment), option.isSelected(), option.isEnabled(), overLimit);
            PaymentMethod method = option.getMethod();
            card.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onPaymentSelected(method);
                }
            });
            binding.payOptionList.addView(card);
        }
        binding.payReview.render(state);
    }

    private static String helpFor(Context context, OrderPayOption option, Fulfilment fulfilment) {
        switch (option.getMethod()) {
            case GCASH:
            case MAYA:
                return context.getString(R.string.order_pay_demo_help);
            case UTANG:
                return option.isEnabled()
                        ? context.getString(R.string.order_pay_utang_help,
                                PesoFormatter.format(option.getAvailableCentavos()))
                        : context.getString(R.string.order_pay_utang_over,
                                PesoFormatter.format(option.getOverLimitByCentavos()),
                                PesoFormatter.format(option.getAvailableCentavos()));
            default:
                return context.getString(fulfilment == Fulfilment.PICKUP
                        ? R.string.order_pay_cash_help_pickup : R.string.order_pay_cash_help_delivery);
        }
    }
}
