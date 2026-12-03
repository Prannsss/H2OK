package com.h2ok.prannsss.app.ui.motion;

import android.view.ViewTreeObserver;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Objects;

/**
 * Motion of one main list for the life of its screen: the first-load entrance (played once, after
 * the first rows appear) and, from then on, the add/remove animation. The add/remove animator is
 * switched on only once the first rows are shown, so it never fights the entrance. The entrance
 * is cancelled when the screen's view lifecycle ends.
 */
public final class ListMotion {

    private final RecyclerView list;
    private final ListEntrance entrance = new ListEntrance();
    private boolean itemAnimatorPending = true;
    @Nullable
    private ViewTreeObserver.OnPreDrawListener animatorListener;

    private ListMotion(RecyclerView list) {
        this.list = list;
    }

    /**
     * Prepares a list for motion and ties it to a view lifecycle.
     *
     * @param list the list
     * @param owner the view lifecycle; the entrance is cancelled when it is destroyed
     * @return the controller; call {@link #onSubmitted()} after each submit
     */
    @NonNull
    public static ListMotion attach(@NonNull RecyclerView list, @NonNull LifecycleOwner owner) {
        Objects.requireNonNull(list, "list");
        Objects.requireNonNull(owner, "owner");
        ListMotion motion = new ListMotion(list);
        list.setItemAnimator(null);
        owner.getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override
            public void onDestroy(@NonNull LifecycleOwner source) {
                motion.cancel();
                source.getLifecycle().removeObserver(this);
            }
        });
        return motion;
    }

    /** Call after the data was given to the adapter. Plays the entrance the first time only. */
    public void onSubmitted() {
        entrance.play(list);
        if (itemAnimatorPending && animatorListener == null) {
            ViewTreeObserver.OnPreDrawListener listener = new ViewTreeObserver.OnPreDrawListener() {
                @Override
                public boolean onPreDraw() {
                    if (list.getChildCount() == 0) {
                        return true;
                    }
                    itemAnimatorPending = false;
                    removeAnimatorListener();
                    ListEntrance.applyItemAnimator(list);
                    return true;
                }
            };
            animatorListener = listener;
            list.getViewTreeObserver().addOnPreDrawListener(listener);
        }
    }

    /** Stops everything and puts the rows at rest. */
    public void cancel() {
        entrance.cancel();
        removeAnimatorListener();
        itemAnimatorPending = false;
    }

    private void removeAnimatorListener() {
        ViewTreeObserver.OnPreDrawListener listener = animatorListener;
        animatorListener = null;
        if (listener != null) {
            ViewTreeObserver observer = list.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.removeOnPreDrawListener(listener);
            }
        }
    }
}
