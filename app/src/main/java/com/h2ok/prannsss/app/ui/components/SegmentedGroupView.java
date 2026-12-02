package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.h2ok.prannsss.app.ui.motion.Haptics;
import com.h2ok.prannsss.app.ui.motion.HapticsEntryPoint;

import dagger.hilt.android.EntryPointAccessors;
import dagger.hilt.internal.GeneratedComponentManagerHolder;

/**
 * A segmented choice (Day / Week / Month, Theme, Delivery / Pickup...): a connected toggle group
 * in the Expressive look (style {@code Widget.H2OK.SegmentedGroup}) that gives a light tick when
 * the person picks another segment. Programmatic changes stay silent.
 */
public class SegmentedGroupView extends MaterialButtonToggleGroup {

    @Nullable
    private Haptics haptics;

    /**
     * Creates a group in code.
     *
     * @param context the view context
     */
    public SegmentedGroupView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates a group from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public SegmentedGroupView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.materialButtonToggleGroupStyle);
    }

    /**
     * Creates a group from XML with a default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public SegmentedGroupView(@NonNull Context context, @Nullable AttributeSet attrs,
            @AttrRes int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            View button = group.findViewById(checkedId);
            if (isChecked && button != null && button.isPressed()) {
                Haptics shared = haptics != null ? haptics : sharedHaptics(getContext());
                if (shared != null) {
                    shared.tick(button);
                }
            }
        });
    }

    /**
     * Replaces the haptics helper (tests, or screens that already hold one).
     *
     * @param haptics the helper, or null to use the app's shared one
     */
    public void setHaptics(@Nullable Haptics haptics) {
        this.haptics = haptics;
    }

    /** The app's shared helper, or null where Hilt is not running (previews, plain tests). */
    @Nullable
    private static Haptics sharedHaptics(@NonNull Context context) {
        Context app = context.getApplicationContext();
        if (!(app instanceof GeneratedComponentManagerHolder)) {
            return null;
        }
        return EntryPointAccessors.fromApplication(app, HapticsEntryPoint.class).haptics();
    }
}
