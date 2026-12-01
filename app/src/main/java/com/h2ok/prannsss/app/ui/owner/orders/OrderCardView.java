package com.h2ok.prannsss.app.ui.owner.orders;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ViewOrderCardBinding;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.order.OrderAction;
import com.h2ok.prannsss.app.ui.buyer.orders.BuyerOrderLabels;
import com.h2ok.prannsss.app.ui.owner.sales.SaleItemSummary;

import java.util.Objects;

/**
 * One order on the owner's Orders tab: number, status, customer, items, when and where, payment
 * and the single primary action. A tap on the card opens the order; a tap on the button runs the
 * action. An order that just arrived gets a "New order" badge and a colored outline.
 */
public class OrderCardView extends MaterialCardView {

    private static final int FRESH_STROKE_DP = 2;

    /** Hears that the owner opened the order. */
    @FunctionalInterface
    public interface OnOpenListener {
        /**
         * Called when the card is tapped.
         *
         * @param orderId the order's id
         */
        void onOpen(@NonNull String orderId);
    }

    /** Hears that the owner tapped the primary action. */
    @FunctionalInterface
    public interface OnActionListener {
        /**
         * Called when the primary button is tapped.
         *
         * @param orderId the order's id
         * @param action the action the button shows
         */
        void onAction(@NonNull String orderId, @NonNull OrderAction action);
    }

    private final ViewOrderCardBinding binding;
    @Nullable
    private OrderCardModel model;
    @Nullable
    private OnOpenListener openListener;
    @Nullable
    private OnActionListener actionListener;

    /**
     * Creates an empty card.
     *
     * @param context the view context
     */
    public OrderCardView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates a card from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public OrderCardView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.materialCardViewStyle);
    }

    /**
     * Creates a card from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public OrderCardView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        binding = ViewOrderCardBinding.inflate(LayoutInflater.from(context), this, true);
        setClickable(true);
        setFocusable(true);
        setOnClickListener(v -> {
            if (model != null && openListener != null) {
                openListener.onOpen(model.getOrder().getId());
            }
        });
        binding.orderCardAction.setOnClickListener(v -> {
            OrderAction action = model == null ? null : model.getPrimaryAction();
            if (model != null && action != null && actionListener != null) {
                actionListener.onAction(model.getOrder().getId(), action);
            }
        });
    }

    /**
     * Sets what happens when the card is tapped.
     *
     * @param listener the listener, may be null
     */
    public void setOnOpenListener(@Nullable OnOpenListener listener) {
        this.openListener = listener;
    }

    /**
     * Sets what happens when the primary button is tapped.
     *
     * @param listener the listener, may be null
     */
    public void setOnActionListener(@Nullable OnActionListener listener) {
        this.actionListener = listener;
    }

    /**
     * Shows an order.
     *
     * @param card what to show, required
     */
    public void bind(@NonNull OrderCardModel card) {
        this.model = Objects.requireNonNull(card, "card");
        Order order = card.getOrder();
        Context context = getContext();
        String number = order.getNumber().getValue();
        binding.orderCardNumber.setText(number);
        binding.orderCardTotal.setText(PesoFormatter.format(order.getTotalCentavos()));
        binding.orderCardStatus.setText(OwnerOrderTexts.statusLabel(order.getStatus()));
        binding.orderCardStatus.setTone(BuyerOrderLabels.tone(order.getStatus()));
        binding.orderCardPayment.setText(OwnerOrderTexts.paymentChip(context, order));
        binding.orderCardFresh.setVisibility(card.isFresh() ? View.VISIBLE : View.GONE);
        binding.orderCardStatus.setVisibility(card.isFresh() ? View.GONE : View.VISIBLE);
        binding.orderCardScheduled.setVisibility(card.isScheduled() ? View.VISIBLE : View.GONE);
        String customer = order.getCustomerName();
        binding.orderCardCustomer.setText(customer == null || customer.isBlank()
                ? context.getString(R.string.owner_orders_customer_unknown) : customer);
        binding.orderCardItems.setText(SaleItemSummary.of(order.getLines()));
        binding.orderCardWhen.setText(OwnerOrderTexts.whenText(context, order, card.getAsOf()));
        String landmark = OwnerOrderTexts.landmark(order);
        binding.orderCardLandmark.setText(landmark == null ? null
                : context.getString(R.string.owner_orders_landmark, landmark));
        binding.orderCardLandmark.setVisibility(landmark == null ? View.GONE : View.VISIBLE);
        showAction(card.getPrimaryAction(), number);
        showHighlight(card.isFresh());
    }

    private void showAction(@Nullable OrderAction action, String number) {
        if (action == null) {
            binding.orderCardAction.setVisibility(View.GONE);
            return;
        }
        String label = getContext().getString(OwnerOrderTexts.actionLabel(action));
        binding.orderCardAction.setText(label);
        binding.orderCardAction.setContentDescription(
                getContext().getString(R.string.owner_orders_action_description, label, number));
        binding.orderCardAction.setVisibility(View.VISIBLE);
    }

    private void showHighlight(boolean fresh) {
        if (fresh) {
            setStrokeColor(MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary));
            setStrokeWidth(Math.round(FRESH_STROKE_DP * getResources().getDisplayMetrics().density));
        } else {
            setStrokeWidth(0);
        }
    }
}
