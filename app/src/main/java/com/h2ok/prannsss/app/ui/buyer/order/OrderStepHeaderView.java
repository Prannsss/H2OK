package com.h2ok.prannsss.app.ui.buyer.order;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewOrderStepHeaderBinding;

import java.util.Objects;

/** The "1 What · 2 How · 3 Pay" header: the current step is filled, finished steps are tinted. */
public class OrderStepHeaderView extends LinearLayout {

    private final ViewOrderStepHeaderBinding binding;
    private OrderStep step = OrderStep.WHAT;

    /**
     * Creates the header.
     *
     * @param context the view context
     */
    public OrderStepHeaderView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the header from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public OrderStepHeaderView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        binding = ViewOrderStepHeaderBinding.inflate(LayoutInflater.from(context), this);
        setStep(OrderStep.WHAT);
    }

    /**
     * Shows which step is current.
     *
     * @param newStep the current step
     */
    public void setStep(@NonNull OrderStep newStep) {
        step = Objects.requireNonNull(newStep, "newStep");
        paint(binding.stepOneNumber, binding.stepOneLabel, OrderStep.WHAT);
        paint(binding.stepTwoNumber, binding.stepTwoLabel, OrderStep.HOW);
        paint(binding.stepThreeNumber, binding.stepThreeLabel, OrderStep.PAY);
        TextView current = step == OrderStep.WHAT ? binding.stepOneLabel
                : step == OrderStep.HOW ? binding.stepTwoLabel : binding.stepThreeLabel;
        setContentDescription(getContext().getString(R.string.order_step_description, step.number(),
                current.getText()));
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    /** Returns the current step. */
    @NonNull
    public OrderStep getStep() {
        return step;
    }

    private void paint(TextView number, TextView label, OrderStep own) {
        int background;
        int numberColor;
        int labelColor;
        if (own == step) {
            background = R.drawable.bg_order_step_current;
            numberColor = com.google.android.material.R.attr.colorOnPrimary;
            labelColor = com.google.android.material.R.attr.colorOnSurface;
        } else if (own.ordinal() < step.ordinal()) {
            background = R.drawable.bg_order_step_done;
            numberColor = com.google.android.material.R.attr.colorOnPrimaryContainer;
            labelColor = com.google.android.material.R.attr.colorOnSurfaceVariant;
        } else {
            background = R.drawable.bg_order_step_upcoming;
            numberColor = com.google.android.material.R.attr.colorOnSurfaceVariant;
            labelColor = com.google.android.material.R.attr.colorOnSurfaceVariant;
        }
        number.setBackgroundResource(background);
        number.setTextColor(MaterialColors.getColor(number, numberColor));
        label.setTextColor(MaterialColors.getColor(label, labelColor));
        label.setTextAppearance(own == step ? R.style.TextAppearance_H2OK_LabelMedium_Emphasized
                : R.style.TextAppearance_H2OK_LabelMedium);
        label.setTextColor(MaterialColors.getColor(label, labelColor));
    }
}
