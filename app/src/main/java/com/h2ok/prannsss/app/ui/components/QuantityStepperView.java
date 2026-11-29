package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.content.res.TypedArray;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewQuantityStepperBinding;

/** Compound "- 2 +" quantity control with 48dp tonal round buttons. */
public class QuantityStepperView extends LinearLayout {

    /** Receives value changes caused by taps or {@link #setValue(int)}. */
    @FunctionalInterface
    public interface OnValueChangeListener {
        /**
         * Called after the value changed.
         *
         * @param view the stepper that changed
         * @param value the new value
         */
        void onValueChanged(@NonNull QuantityStepperView view, int value);
    }

    private static final int DEFAULT_MIN = 0;
    private static final int DEFAULT_MAX = 99;
    private static final int STEP = 1;

    private final ViewQuantityStepperBinding binding;
    private int minValue = DEFAULT_MIN;
    private int maxValue = DEFAULT_MAX;
    private int value = 0;
    @Nullable
    private OnValueChangeListener listener;

    /**
     * Creates a stepper with the default range 0..99.
     *
     * @param context the view context
     */
    public QuantityStepperView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates a stepper from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public QuantityStepperView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    /**
     * Creates a stepper from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public QuantityStepperView(@NonNull Context context, @Nullable AttributeSet attrs,
            @AttrRes int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        binding = ViewQuantityStepperBinding.inflate(LayoutInflater.from(context), this);

        int initial = DEFAULT_MIN;
        boolean hasValue = false;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.QuantityStepperView,
                    defStyleAttr, 0);
            try {
                minValue = a.getInt(R.styleable.QuantityStepperView_minValue, DEFAULT_MIN);
                maxValue = a.getInt(R.styleable.QuantityStepperView_maxValue, DEFAULT_MAX);
                hasValue = a.hasValue(R.styleable.QuantityStepperView_value);
                initial = a.getInt(R.styleable.QuantityStepperView_value, minValue);
            } finally {
                a.recycle();
            }
        }
        if (maxValue < minValue) {
            maxValue = minValue;
        }
        value = clamp(hasValue ? initial : minValue);

        binding.stepperMinus.setOnClickListener(v -> changeBy(-STEP));
        binding.stepperPlus.setOnClickListener(v -> changeBy(STEP));
        BounceTouchHelper.attach(binding.stepperMinus);
        BounceTouchHelper.attach(binding.stepperPlus);
        render();
    }

    /**
     * Returns the current value.
     *
     * @return the value, within min and max
     */
    public int getValue() {
        return value;
    }

    /**
     * Returns the lowest allowed value.
     *
     * @return the minimum
     */
    public int getMinValue() {
        return minValue;
    }

    /**
     * Returns the highest allowed value.
     *
     * @return the maximum
     */
    public int getMaxValue() {
        return maxValue;
    }

    /**
     * Sets the value, clamped to [min, max]. Notifies the listener if it changed.
     *
     * @param newValue the requested value
     */
    public void setValue(int newValue) {
        int clamped = clamp(newValue);
        if (clamped == value) {
            return;
        }
        value = clamped;
        render();
        if (listener != null) {
            listener.onValueChanged(this, value);
        }
    }

    /**
     * Sets the lowest allowed value. The maximum is raised if needed and the value is clamped.
     *
     * @param min the new minimum
     */
    public void setMinValue(int min) {
        minValue = min;
        if (maxValue < minValue) {
            maxValue = minValue;
        }
        value = clamp(value);
        render();
    }

    /**
     * Sets the highest allowed value (never below the minimum). The value is clamped.
     *
     * @param max the new maximum
     */
    public void setMaxValue(int max) {
        maxValue = Math.max(max, minValue);
        value = clamp(value);
        render();
    }

    /**
     * Sets the change listener.
     *
     * @param listener the listener, or null to remove it
     */
    public void setOnValueChangeListener(@Nullable OnValueChangeListener listener) {
        this.listener = listener;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        render();
    }

    private void changeBy(int delta) {
        setValue(value + delta);
    }

    private int clamp(int v) {
        return Math.max(minValue, Math.min(maxValue, v));
    }

    private void render() {
        binding.stepperValue.setText(String.valueOf(value));
        binding.stepperMinus.setEnabled(isEnabled() && value > minValue);
        binding.stepperPlus.setEnabled(isEnabled() && value < maxValue);
    }

    // The merged children share ids across instances, so each stepper saves only its own state.
    @Override
    protected void dispatchSaveInstanceState(@NonNull SparseArray<Parcelable> container) {
        dispatchFreezeSelfOnly(container);
    }

    @Override
    protected void dispatchRestoreInstanceState(@NonNull SparseArray<Parcelable> container) {
        dispatchThawSelfOnly(container);
    }

    @Nullable
    @Override
    protected Parcelable onSaveInstanceState() {
        SavedState state = new SavedState(super.onSaveInstanceState());
        state.value = value;
        return state;
    }

    @Override
    protected void onRestoreInstanceState(@Nullable Parcelable state) {
        if (!(state instanceof SavedState)) {
            super.onRestoreInstanceState(state);
            return;
        }
        SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        value = clamp(saved.value);
        render();
    }

    static final class SavedState extends BaseSavedState {
        private int value;

        SavedState(@Nullable Parcelable superState) {
            super(superState);
        }

        private SavedState(Parcel in) {
            super(in);
            value = in.readInt();
        }

        @Override
        public void writeToParcel(@NonNull Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeInt(value);
        }

        public static final Creator<SavedState> CREATOR = new Creator<SavedState>() {
            @Override
            public SavedState createFromParcel(Parcel in) {
                return new SavedState(in);
            }

            @Override
            public SavedState[] newArray(int size) {
                return new SavedState[size];
            }
        };
    }
}
