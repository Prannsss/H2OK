package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewProfileCardBinding;
import com.h2ok.prannsss.app.ui.common.ProfileSummary;

import java.util.Objects;

/**
 * A tappable card with a round initial avatar, the person's name, their email and a chevron. It
 * opens the profile screen; owners and buyers can both use it.
 */
public class ProfileCardView extends MaterialCardView {

    private final ViewProfileCardBinding binding;

    /**
     * Creates the card in code.
     *
     * @param context the view context
     */
    public ProfileCardView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the card from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public ProfileCardView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, R.attr.settingsRowStyle);
    }

    /**
     * Creates the card from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public ProfileCardView(@NonNull Context context, @Nullable AttributeSet attrs,
            int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        binding = ViewProfileCardBinding.inflate(LayoutInflater.from(context), this);
        setClickable(true);
        setFocusable(true);
        setSummary(ProfileSummary.ofEmail(null));
    }

    /**
     * Shows a summary. A missing name shows "Your profile"; a missing email hides that line.
     *
     * @param summary what to show, not null
     */
    public void setSummary(@NonNull ProfileSummary summary) {
        Objects.requireNonNull(summary, "summary");
        binding.profileCardAvatar.setText(summary.getInitial());
        binding.profileCardAvatar.setContentDescription(getContext().getString(
                R.string.profile_card_avatar_description, summary.getInitial()));
        String name = summary.getName();
        binding.profileCardName.setText(name == null || name.isEmpty()
                ? getContext().getString(R.string.profile_card_fallback_name) : name);
        String email = summary.getEmail();
        boolean hasEmail = email != null && !email.isEmpty();
        binding.profileCardEmail.setText(hasEmail ? email : "");
        binding.profileCardEmail.setVisibility(hasEmail ? View.VISIBLE : View.GONE);
    }
}
