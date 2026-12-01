package com.h2ok.prannsss.app.ui.buyer.order;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ItemOrderReviewRowBinding;
import com.h2ok.prannsss.app.databinding.ViewOrderReviewBinding;
import com.h2ok.prannsss.app.domain.PriceBreakdown;
import com.h2ok.prannsss.app.domain.PricedLine;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.order.SlotOption;

import java.util.Objects;

/** The review card of step 3: the lines, fees, deposit and total, then how, where, when and how it is paid. */
public class OrderReviewView extends MaterialCardView {

    private final ViewOrderReviewBinding binding;

    /**
     * Creates the card.
     *
     * @param context the view context
     */
    public OrderReviewView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the card from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public OrderReviewView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs, com.google.android.material.R.attr.materialCardViewStyle);
        binding = ViewOrderReviewBinding.inflate(LayoutInflater.from(context), this);
    }

    /**
     * Draws the review for a state.
     *
     * @param state the screen state
     */
    public void render(@NonNull NewOrderState state) {
        Objects.requireNonNull(state, "state");
        PriceBreakdown quote = state.getQuote();
        if (quote == null) {
            setVisibility(GONE);
            return;
        }
        setVisibility(VISIBLE);
        Context context = getContext();
        binding.reviewLines.removeAllViews();
        for (PricedLine line : quote.getLines()) {
            addRow(binding.reviewLines, context.getString(R.string.order_review_line, line.getCount(),
                    line.getName()), PesoFormatter.format(line.getLineTotalCentavos()));
        }
        binding.reviewFees.removeAllViews();
        if (quote.getDeliveryFeeCentavos() > 0L) {
            addRow(binding.reviewFees, context.getString(R.string.order_review_delivery_fee),
                    PesoFormatter.format(quote.getDeliveryFeeCentavos()));
        }
        if (quote.getFetchFeeCentavos() > 0L) {
            addRow(binding.reviewFees, context.getString(R.string.order_review_fetch_fee),
                    PesoFormatter.format(quote.getFetchFeeCentavos()));
        }
        if (quote.getDepositCentavos() > 0L) {
            addRow(binding.reviewFees, context.getString(R.string.order_review_deposit,
                    quote.getBorrowedGallons()), PesoFormatter.format(quote.getDepositCentavos()));
        }
        binding.reviewFees.setVisibility(binding.reviewFees.getChildCount() == 0 ? GONE : VISIBLE);
        binding.reviewTotal.setAmount(quote.getTotalCentavos());

        Fulfilment fulfilment = state.getDraft().getFulfilment();
        binding.reviewFulfilment.setText(reviewFulfilment(fulfilment));
        Address address = state.getDraft().getAddress();
        boolean delivering = fulfilment != Fulfilment.PICKUP;
        binding.reviewAddress.setText(address == null ? "" : address.singleLine());
        binding.reviewAddress.setVisibility(delivering && address != null ? View.VISIBLE : View.GONE);
        SlotOption slot = state.getDraft().getSlot();
        binding.reviewSlot.setText(slot == null ? "" : context.getString(R.string.order_review_when,
                OrderTexts.dateFull(context, slot.getDate(), state.getToday()), OrderTexts.slot(slot)));
        binding.reviewSlot.setVisibility(delivering && slot != null ? View.VISIBLE : View.GONE);
        binding.reviewPayment.setText(context.getString(R.string.order_review_paying,
                context.getString(OrderTexts.paymentName(state.getPaymentMethod(), fulfilment))));
        setContentDescription(context.getString(R.string.order_review_summary_description,
                quote.getLines().size(), PesoFormatter.format(quote.getTotalCentavos())));
    }

    private int reviewFulfilment(Fulfilment fulfilment) {
        switch (fulfilment) {
            case DELIVERY:
                return R.string.order_review_delivery;
            case FETCH_REFILL:
                return R.string.order_review_fetch;
            default:
                return R.string.order_review_pickup;
        }
    }

    private void addRow(LinearLayout parent, String label, String value) {
        ItemOrderReviewRowBinding row = ItemOrderReviewRowBinding.inflate(LayoutInflater.from(getContext()),
                parent, false);
        row.reviewRowLabel.setText(label);
        row.reviewRowValue.setText(value);
        parent.addView(row.getRoot());
    }
}
