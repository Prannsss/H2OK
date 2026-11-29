package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.content.res.TypedArray;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewQuantityStepperBinding;

/** Compound "- 2 +" quantity control with 48dp tonal round buttons. */
public class QuantityStepperView extends android.widget.LinearLayout {

    /** Receives value changes caused by taps or {@link #setValue(int)}. */
    public interface OnValueChangeListener {
        void onValueChanged(@NonNull QuantityStepperView view, int value);
    }

    private final ViewQuantityStepperBinding binding;
    private int minValue = 0;
    private int maxValue = 99;
    private int value = 0;
    @Nullable
    private OnValueChangeListener listener;

    public QuantityStepperView(@NonNull Context context) {
        this(context, null);
    }

    public QuantityStepperView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public QuantityStepperView(@NonNull Context context, @Nullable AttributeSet attrs,
            int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        binding = ViewQuantityStepperBinding.inflate(LayoutInflater.from(context), this);

        int initial = 0;
        boolean hasValue = false;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.QuantityStepperView,
                    defStyleAttr, 0);
            try {
                minValue = a.getInt(R.styleable.QuantityStepperView_minValue, 0);
                maxValue = a.getInt(R.styleable.QuantityStepperView_maxValue, 99);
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

        binding.stepperMinus.setOnClickListener(v -> changeBy(-1));
        binding.stepperPlus.setOnClickListener(v -> changeBy(1));
        BounceTouchHelper.attach(binding.stepperMinus);
        BounceTouchHelper.attach(binding.stepperPlus);
        render();
    }

    public int getValue() {
        return value;
    }

    public int getMinValue() {
        return minValue;
    }

    public int getMaxValue() {
        return maxValue;
    }

    /** Sets the value, clamped to [min, max]. Notifies the listener if it changed. */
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

    public void setMinValue(int min) {
        minValue = min;
        if (maxValue < minValue) {
            maxValue = minValue;
        }
        value = clamp(value);
        render();
    }

    public void setMaxValue(int max) {
        maxValue = Math.max(max, minValue);
        value = clamp(value);
        render();
    }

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
    protected void dispatchSaveInstanceState(SparseArray<Parcelable> container) {
        dispatchFreezeSelfOnly(container);
    }

    @Override
    protected void dispatchRestoreInstanceState(SparseArray<Parcelable> container) {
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
    protected void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof SavedState)) {
            super.onRestoreInstanceState(state);
            return;
        }
        SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        value = clamp(saved.value);
        render();
    }

    static class SavedState extends BaseSavedState {
        int value;

        SavedState(Parcelable superState) {
            super(superState);
        }

        private SavedState(Parcel in) {
            super(in);
            value = in.readInt();
        }

        @Override
        public void writeToParcel(Parcel out, int flags) {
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
