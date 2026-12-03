package com.h2ok.prannsss.app.ui.auth;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.AuthStepHeaderBinding;
import com.h2ok.prannsss.app.ui.motion.MeterAnimator;

/** Header for multi-step forms: "Step 1 of 2", the step title and a wavy progress bar. */
public class StepHeaderView extends LinearLayout {

    private static final int PERCENT_FULL = 100;

    private final AuthStepHeaderBinding binding;

    /**
     * Creates the view from XML.
     *
     * @param context the context
     * @param attrs the attributes
     */
    public StepHeaderView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        binding = AuthStepHeaderBinding.inflate(LayoutInflater.from(context), this);
    }

    /**
     * Shows a step.
     *
     * @param current one-based current step
     * @param total number of steps
     * @param title the step title, not null
     */
    public void setStep(int current, int total, @NonNull CharSequence title) {
        binding.stepLabel.setText(getContext().getString(R.string.auth_step_progress,
                current, total));
        binding.stepTitle.setText(title);
        binding.stepProgress.setMax(PERCENT_FULL);
        MeterAnimator.animateTo(binding.stepProgress,
                current * PERCENT_FULL / Math.max(total, 1));
    }
}
