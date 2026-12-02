package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ViewUtangMeterBinding;
import com.h2ok.prannsss.app.domain.customer.CreditStatus;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.ui.motion.MeterAnimator;

import java.util.Objects;

/**
 * A bar that shows how much of the utang limit a customer has used, with the text "₱300.00 of
 * ₱500.00 limit". The bar turns the warning color from 80 % and the error color at the limit.
 */
public class UtangMeterView extends LinearLayout {

    private final ViewUtangMeterBinding binding;

    /**
     * Creates the meter in code.
     *
     * @param context the view context
     */
    public UtangMeterView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the meter from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public UtangMeterView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        binding = ViewUtangMeterBinding.inflate(LayoutInflater.from(context), this);
    }

    /**
     * Shows how much of the limit the customer uses.
     *
     * @param customer the customer, required
     */
    public void setCustomer(@NonNull Customer customer) {
        Objects.requireNonNull(customer, "customer");
        CreditStatus status = CreditStatus.of(customer);
        int percent = CreditStatus.percentUsed(customer);
        @AttrRes int colorAttr = androidx.appcompat.R.attr.colorPrimary;
        if (status == CreditStatus.LIMIT) {
            colorAttr = androidx.appcompat.R.attr.colorError;
        } else if (status == CreditStatus.NEAR) {
            colorAttr = R.attr.colorWarning;
        }
        binding.utangMeterBar.setIndicatorColor(MaterialColors.getColor(this, colorAttr));
        MeterAnimator.animateTo(binding.utangMeterBar, Math.min(percent, 100));
        String balance = PesoFormatter.format(customer.getBalanceCentavos());
        String limit = PesoFormatter.format(customer.getCreditLimitCentavos());
        binding.utangMeterCaption.setText(getContext().getString(R.string.customers_meter_caption,
                balance, limit, percent));
        setContentDescription(getContext().getString(R.string.customers_meter_description,
                balance, limit, percent));
    }
}
