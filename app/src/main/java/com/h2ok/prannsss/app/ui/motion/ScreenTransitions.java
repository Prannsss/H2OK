package com.h2ok.prannsss.app.ui.motion;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.google.android.material.transition.MaterialFadeThrough;
import com.google.android.material.transition.MaterialSharedAxis;
import com.google.android.material.transition.SlideDistanceProvider;
import com.google.android.material.transition.VisibilityAnimatorProvider;
import com.h2ok.prannsss.app.R;

import java.util.Objects;

/**
 * Sets the Material transitions of a Fragment. Call once from {@code onCreate}, before the view
 * exists. Detail screens use a short shared axis (slide a few dp and fade); tabs fade through.
 * A tab switch, from wherever the user is, fades through on both sides (see
 * {@link #forTabSwitch}).
 */
public final class ScreenTransitions {

    private ScreenTransitions() {
    }

    /**
     * Shared axis X for a screen you go deeper into and come back from. Apply it to both the
     * list screen and the detail screen so the pair moves together.
     *
     * @param fragment the fragment, not yet created
     */
    public static void forDetail(@NonNull Fragment fragment) {
        Objects.requireNonNull(fragment, "fragment");
        Context context = fragment.requireContext();
        fragment.setEnterTransition(sharedAxis(context, true));
        fragment.setReturnTransition(sharedAxis(context, false));
        fragment.setExitTransition(sharedAxis(context, true));
        fragment.setReenterTransition(sharedAxis(context, false));
    }

    /**
     * Fade through for a bottom navigation tab.
     *
     * @param fragment the fragment, not yet created
     */
    public static void forTab(@NonNull Fragment fragment) {
        Objects.requireNonNull(fragment, "fragment");
        Context context = fragment.requireContext();
        fragment.setEnterTransition(fadeThrough(context));
        fragment.setReturnTransition(fadeThrough(context));
        fragment.setExitTransition(fadeThrough(context));
        fragment.setReenterTransition(fadeThrough(context));
    }

    /**
     * A short fade through on all four transitions of a screen, used while the user switches
     * between bottom navigation tabs. Both the screen that leaves and the one that arrives get
     * it, so a tab switch is one cheap fade instead of a slide on one side and a fade on the
     * other. See {@link TabSwitchTransitions}.
     *
     * @param fragment a fragment that is already attached to its host
     */
    public static void forTabSwitch(@NonNull Fragment fragment) {
        Objects.requireNonNull(fragment, "fragment");
        Context context = fragment.requireContext();
        fragment.setEnterTransition(tabSwitch(context));
        fragment.setReturnTransition(tabSwitch(context));
        fragment.setExitTransition(tabSwitch(context));
        fragment.setReenterTransition(tabSwitch(context));
    }

    @NonNull
    private static MaterialFadeThrough tabSwitch(@NonNull Context context) {
        MaterialFadeThrough transition = new MaterialFadeThrough();
        transition.setDuration(Motion.duration(context,
                com.google.android.material.R.attr.motionDurationShort4,
                context.getResources().getInteger(R.integer.motion_tab_switch_duration)));
        return transition;
    }

    @NonNull
    private static MaterialSharedAxis sharedAxis(@NonNull Context context, boolean forward) {
        MaterialSharedAxis transition = new MaterialSharedAxis(MaterialSharedAxis.X, forward);
        transition.setDuration(duration(context));
        VisibilityAnimatorProvider primary = transition.getPrimaryAnimatorProvider();
        if (primary instanceof SlideDistanceProvider) {
            ((SlideDistanceProvider) primary).setSlideDistance(
                    context.getResources().getDimensionPixelSize(
                            R.dimen.motion_shared_axis_distance));
        }
        return transition;
    }

    @NonNull
    private static MaterialFadeThrough fadeThrough(@NonNull Context context) {
        MaterialFadeThrough transition = new MaterialFadeThrough();
        transition.setDuration(duration(context));
        return transition;
    }

    private static long duration(@NonNull Context context) {
        return Motion.duration(context, com.google.android.material.R.attr.motionDurationMedium2,
                context.getResources().getInteger(R.integer.motion_screen_transition_duration));
    }
}
