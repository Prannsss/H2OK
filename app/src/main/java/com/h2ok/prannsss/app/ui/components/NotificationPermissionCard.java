package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewNotificationPermissionCardBinding;

/**
 * A short rationale for the notification permission with "Turn on" and "Not now". It only draws and
 * reports taps; deciding when to show it is the job of
 * {@link com.h2ok.prannsss.app.notifications.NotificationPermissionPrompter}.
 */
public class NotificationPermissionCard extends MaterialCardView {

    /** Called when a button of the card is tapped. */
    public interface OnActionListener {

        /** Called when "Turn on" is tapped. */
        void onTurnOn();

        /** Called when "Not now" is tapped. */
        void onNotNow();
    }

    private final ViewNotificationPermissionCardBinding binding;
    @Nullable
    private OnActionListener listener;

    /**
     * Creates the card.
     *
     * @param context the view context
     */
    public NotificationPermissionCard(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the card from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public NotificationPermissionCard(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.materialCardViewStyle);
    }

    /**
     * Creates the card from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public NotificationPermissionCard(@NonNull Context context, @Nullable AttributeSet attrs,
            @AttrRes int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        binding = ViewNotificationPermissionCardBinding.inflate(LayoutInflater.from(context), this);
        setCardElevation(0f);
        setRadius(getResources().getDimension(R.dimen.card_corner));
        setCardBackgroundColor(MaterialColors.getColor(this,
                com.google.android.material.R.attr.colorSurfaceContainer));
        binding.permissionTurnOn.setOnClickListener(v -> {
            if (listener != null) {
                listener.onTurnOn();
            }
        });
        binding.permissionNotNow.setOnClickListener(v -> {
            if (listener != null) {
                listener.onNotNow();
            }
        });
    }

    /**
     * Sets who hears about the taps.
     *
     * @param listener the listener, or null for none
     */
    public void setOnActionListener(@Nullable OnActionListener listener) {
        this.listener = listener;
    }
}
