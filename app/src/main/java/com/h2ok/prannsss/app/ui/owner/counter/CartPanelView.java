package com.h2ok.prannsss.app.ui.owner.counter;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ItemCartLineBinding;
import com.h2ok.prannsss.app.databinding.ViewCartPanelBinding;
import com.h2ok.prannsss.app.domain.CartLine;

import java.util.Objects;

/**
 * The cart at the bottom of the counter: its lines with - and + steppers, the total, a Clear
 * button and the big Charge button. It only shows what it is given and reports taps; the owner's
 * "Are you sure?" questions are asked by whoever listens.
 */
public class CartPanelView extends MaterialCardView {

    /** Receives the owner's actions on the cart. */
    public interface Listener {
        /**
         * One more of a product was asked for.
         *
         * @param line the product
         */
        void onIncrease(@NonNull CartLine line);

        /**
         * One fewer of a product was asked for.
         *
         * @param line the product
         */
        void onDecrease(@NonNull CartLine line);

        /** Clear was tapped. */
        void onClear();

        /** Charge was tapped. */
        void onCharge();
    }

    private static final float MAX_LINES_HEIGHT_FRACTION = 0.28f;

    private final ViewCartPanelBinding binding;
    private CartSummary summary = CartSummary.empty();
    @Nullable
    private Listener listener;

    /**
     * Creates a cart panel.
     *
     * @param context the view context
     */
    public CartPanelView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates a cart panel from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public CartPanelView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.materialCardViewFilledStyle);
    }

    /**
     * Creates a cart panel from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public CartPanelView(@NonNull Context context, @Nullable AttributeSet attrs,
            @AttrRes int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        binding = ViewCartPanelBinding.inflate(LayoutInflater.from(context), this);
        setCardBackgroundColor(MaterialColors.getColor(this,
                com.google.android.material.R.attr.colorSurfaceContainerHigh));
        binding.cartScroll.setMaxHeightPx(Math.round(
                getResources().getDisplayMetrics().heightPixels * MAX_LINES_HEIGHT_FRACTION));
        binding.cartClear.setOnClickListener(v -> {
            if (listener != null) {
                listener.onClear();
            }
        });
        binding.cartCharge.setOnClickListener(v -> {
            if (listener != null) {
                listener.onCharge();
            }
        });
        render();
    }

    /**
     * Sets who hears about taps.
     *
     * @param newListener the listener, or null to remove it
     */
    public void setListener(@Nullable Listener newListener) {
        this.listener = newListener;
    }

    /**
     * Shows a cart.
     *
     * @param newSummary the lines, count and total
     */
    public void setSummary(@NonNull CartSummary newSummary) {
        this.summary = Objects.requireNonNull(newSummary, "newSummary");
        render();
    }

    /** Returns the cart being shown. */
    @NonNull
    public CartSummary getSummary() {
        return summary;
    }

    /**
     * Enables or disables Charge and Clear, for example while a sale is saving.
     *
     * @param enabled false to lock the panel
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        render();
    }

    private void render() {
        boolean empty = summary.isEmpty();
        binding.cartTitle.setText(empty
                ? getResources().getString(R.string.counter_cart_title)
                : getResources().getString(R.string.counter_cart_title) + " · "
                        + getResources().getQuantityString(R.plurals.counter_cart_items,
                                summary.getItemCount(), summary.getItemCount()));
        binding.cartClear.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.cartClear.setEnabled(isEnabled());
        binding.cartEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.cartScroll.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.cartTotal.setAmount(summary.getTotalCentavos());
        binding.cartCharge.setEnabled(!empty && isEnabled());
        binding.cartCharge.setText(empty
                ? getResources().getString(R.string.counter_cart_charge_empty)
                : getResources().getString(R.string.counter_cart_charge,
                        PesoFormatter.format(summary.getTotalCentavos())));
        renderLines();
    }

    private void renderLines() {
        binding.cartLines.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(getContext());
        for (CartEntry entry : summary.getEntries()) {
            ItemCartLineBinding row = ItemCartLineBinding.inflate(inflater, binding.cartLines, false);
            String total = PesoFormatter.format(entry.getLineTotalCentavos());
            row.cartLineName.setText(entry.getName());
            row.cartLineTotal.setText(getResources().getString(R.string.counter_cart_line_each,
                    PesoFormatter.format(entry.getUnitPriceCentavos())) + " · " + total);
            row.getRoot().setContentDescription(getResources().getString(
                    R.string.counter_cart_line_description, entry.getName(), entry.getCount(), total));
            row.cartLineStepper.setMaxValue(CounterViewModel.MAX_PER_LINE);
            row.cartLineStepper.setValue(entry.getCount());
            row.cartLineStepper.setEnabled(isEnabled());
            row.cartLineStepper.setOnValueChangeListener((view, value) -> {
                if (listener == null) {
                    return;
                }
                if (value > entry.getCount()) {
                    listener.onIncrease(entry.getLine());
                } else {
                    listener.onDecrease(entry.getLine());
                }
            });
            binding.cartLines.addView(row.getRoot());
        }
    }
}
