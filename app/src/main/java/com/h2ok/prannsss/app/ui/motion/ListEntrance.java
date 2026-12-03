package com.h2ok.prannsss.app.ui.motion;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.Interpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * First-load entrance for a list: the visible rows fade in and rise a few dp, one after another
 * (the delay is capped, so a long list never waits). One instance belongs to one screen
 * (create it as a Fragment field); {@link #play} runs the entrance only the first time rows are
 * on screen, never on later data refreshes. With "Remove animations" nothing moves.
 */
public final class ListEntrance {

    private boolean played;
    @Nullable
    private RecyclerView pendingList;
    @Nullable
    private ViewTreeObserver.OnPreDrawListener pendingListener;
    private final List<View> animating = new ArrayList<>();

    /**
     * Asks for the entrance. Call it after the data was given to the adapter; it waits until rows
     * exist, plays once, and ignores every later call.
     *
     * @param list the list, already attached or about to be
     */
    public void play(@NonNull RecyclerView list) {
        Objects.requireNonNull(list, "list");
        if (played || pendingListener != null) {
            return;
        }
        if (!Motion.animationsEnabled(list.getContext())) {
            played = true;
            return;
        }
        ViewTreeObserver.OnPreDrawListener listener = new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                if (list.getChildCount() == 0) {
                    return true;
                }
                removePending();
                played = true;
                start(list);
                return true;
            }
        };
        pendingList = list;
        pendingListener = listener;
        list.getViewTreeObserver().addOnPreDrawListener(listener);
    }

    /**
     * Stops the entrance and puts the rows back at rest. Call from {@code onDestroyView}.
     */
    public void cancel() {
        removePending();
        for (View row : new ArrayList<>(animating)) {
            row.animate().cancel();
            rest(row);
        }
        animating.clear();
    }

    /**
     * Gives the list the standard add and remove animation, or none when animations are off.
     *
     * @param list the list
     */
    public static void applyItemAnimator(@NonNull RecyclerView list) {
        Objects.requireNonNull(list, "list");
        if (!Motion.animationsEnabled(list.getContext())) {
            list.setItemAnimator(null);
            return;
        }
        DefaultItemAnimator animator = new DefaultItemAnimator();
        animator.setSupportsChangeAnimations(false);
        long duration = Motion.duration(list.getContext(),
                com.google.android.material.R.attr.motionDurationMedium2,
                list.getResources().getInteger(R.integer.motion_list_entrance_duration));
        animator.setAddDuration(duration);
        animator.setRemoveDuration(duration);
        animator.setMoveDuration(duration);
        list.setItemAnimator(animator);
    }

    private void removePending() {
        RecyclerView list = pendingList;
        ViewTreeObserver.OnPreDrawListener listener = pendingListener;
        pendingList = null;
        pendingListener = null;
        if (list != null && listener != null) {
            ViewTreeObserver observer = list.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.removeOnPreDrawListener(listener);
            }
        }
    }

    private void start(@NonNull RecyclerView list) {
        float rise = list.getResources().getDimension(R.dimen.motion_list_rise_distance);
        long step = list.getResources().getInteger(R.integer.motion_list_stagger_step);
        int cap = list.getResources().getInteger(R.integer.motion_list_stagger_cap);
        long duration = Motion.duration(list.getContext(),
                com.google.android.material.R.attr.motionDurationMedium2,
                list.getResources().getInteger(R.integer.motion_list_entrance_duration));
        Interpolator easing = (Interpolator) Motion.interpolator(list.getContext(),
                com.google.android.material.R.attr.motionEasingEmphasizedDecelerateInterpolator);
        int count = list.getChildCount();
        for (int i = 0; i < count; i++) {
            View row = list.getChildAt(i);
            row.setAlpha(0f);
            row.setTranslationY(rise);
            animating.add(row);
            row.animate().alpha(1f).translationY(0f)
                    .setStartDelay(Math.min(i, cap) * step)
                    .setDuration(duration)
                    .setInterpolator(easing)
                    .setListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationCancel(Animator animation) {
                            rest(row);
                        }

                        @Override
                        public void onAnimationEnd(Animator animation) {
                            rest(row);
                            animating.remove(row);
                        }
                    })
                    .start();
        }
    }

    private static void rest(@NonNull View row) {
        row.setAlpha(1f);
        row.setTranslationY(0f);
    }
}
