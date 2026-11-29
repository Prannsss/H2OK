package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.ContextThemeWrapper;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;

import java.util.Objects;

/**
 * Non-clickable status tag. The tone picks a container / on-container color pair; the label is
 * always shown so status is never conveyed by color alone.
 */
public class StatusChip extends Chip {

    /** Color roles for a status tag. */
    public enum Tone {
        NEUTRAL(com.google.android.material.R.attr.colorSurfaceContainerHighest,
                com.google.android.material.R.attr.colorOnSurface),
        PRIMARY(com.google.android.material.R.attr.colorPrimaryContainer,
                com.google.android.material.R.attr.colorOnPrimaryContainer),
        SECONDARY(com.google.android.material.R.attr.colorSecondaryContainer,
                com.google.android.material.R.attr.colorOnSecondaryContainer),
        TERTIARY(com.google.android.material.R.attr.colorTertiaryContainer,
                com.google.android.material.R.attr.colorOnTertiaryContainer),
        SUCCESS(R.attr.colorSuccessContainer, R.attr.colorOnSuccessContainer),
        WARNING(R.attr.colorWarningContainer, R.attr.colorOnWarningContainer),
        ERROR(com.google.android.material.R.attr.colorErrorContainer,
                com.google.android.material.R.attr.colorOnErrorContainer);

        @AttrRes
        private final int containerAttr;
        @AttrRes
        private final int onContainerAttr;

        Tone(@AttrRes int containerAttr, @AttrRes int onContainerAttr) {
            this.containerAttr = containerAttr;
            this.onContainerAttr = onContainerAttr;
        }
    }

    private static final int DEFAULT_TONE_INDEX = 0;

    private Tone tone = Tone.NEUTRAL;

    /**
     * Creates a chip with the neutral tone.
     *
     * @param context the view context
     */
    public StatusChip(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates a chip from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public StatusChip(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.chipStyle);
    }

    /**
     * Creates a chip from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public StatusChip(@NonNull Context context, @Nullable AttributeSet attrs,
            @AttrRes int defStyleAttr) {
        super(new ContextThemeWrapper(context, R.style.ThemeOverlay_H2OK_StatusChip), attrs,
                defStyleAttr);
        setClickable(false);
        setFocusable(false);
        setCheckable(false);
        setCloseIconVisible(false);

        Tone initial = Tone.NEUTRAL;
        if (attrs != null) {
            TypedArray a = getContext().obtainStyledAttributes(attrs, R.styleable.StatusChip,
                    defStyleAttr, 0);
            try {
                int index = a.getInt(R.styleable.StatusChip_chipTone, DEFAULT_TONE_INDEX);
                Tone[] tones = Tone.values();
                initial = tones[Math.max(0, Math.min(tones.length - 1, index))];
            } finally {
                a.recycle();
            }
        }
        setTone(initial);
    }

    /**
     * Returns the current tone.
     *
     * @return the tone, never null
     */
    @NonNull
    public Tone getTone() {
        return tone;
    }

    /**
     * Sets the tone and recolors the chip.
     *
     * @param tone the new tone
     */
    public void setTone(@NonNull Tone tone) {
        Objects.requireNonNull(tone, "tone");
        this.tone = tone;
        int container = MaterialColors.getColor(this, tone.containerAttr);
        int onContainer = MaterialColors.getColor(this, tone.onContainerAttr);
        setChipBackgroundColor(ColorStateList.valueOf(container));
        setTextColor(onContainer);
    }
}
