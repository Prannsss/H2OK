package com.h2ok.prannsss.app.ui.motion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Guards the leak the pre-draw watcher exists for: a pre-draw listener that is still waiting when
 * its screen goes away must not stay on the window and run on every frame.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class PreDrawWatcherTest {

    private FrameLayout root;
    private View child;
    private ViewTreeObserver windowObserver;

    private void attachedChild() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        root = new FrameLayout(activity);
        activity.setContentView(root);
        child = new View(activity);
        root.addView(child);
        windowObserver = root.getViewTreeObserver();
    }

    @Test
    public void keepsRunningUntilTheStepIsDoneThenLeavesTheObserver() {
        attachedChild();
        AtomicInteger frames = new AtomicInteger();
        PreDrawWatcher watcher = new PreDrawWatcher(child, () -> frames.incrementAndGet() == 3);
        watcher.start();
        assertTrue(watcher.isRegistered());

        for (int i = 0; i < 6; i++) {
            windowObserver.dispatchOnPreDraw();
        }

        assertEquals("the step must not run after it said it was done", 3, frames.get());
        assertFalse(watcher.isRunning());
        assertFalse(watcher.isRegistered());
    }

    @Test
    public void aViewThatLeavesTheWindowTakesTheListenerWithIt() {
        attachedChild();
        AtomicInteger frames = new AtomicInteger();
        PreDrawWatcher watcher = new PreDrawWatcher(child, () -> {
            frames.incrementAndGet();
            return false;
        });
        watcher.start();
        windowObserver.dispatchOnPreDraw();
        assertEquals(1, frames.get());

        // The screen is replaced: its view is removed before the owner gets to clean up.
        root.removeView(child);
        windowObserver.dispatchOnPreDraw();
        windowObserver.dispatchOnPreDraw();
        assertEquals("a dead screen must not run on the window's frames", 1, frames.get());
        assertFalse(watcher.isRegistered());

        // Cleaning up afterwards is harmless.
        watcher.stop();
        assertFalse(watcher.isRunning());
    }

    @Test
    public void startedBeforeAttachingJoinsWhenTheViewAttaches() {
        attachedChild();
        root.removeView(child);
        AtomicInteger frames = new AtomicInteger();
        PreDrawWatcher watcher = new PreDrawWatcher(child, () -> {
            frames.incrementAndGet();
            return true;
        });
        watcher.start();
        assertFalse(watcher.isRegistered());

        root.addView(child);
        assertTrue(watcher.isRegistered());
        windowObserver.dispatchOnPreDraw();
        assertEquals(1, frames.get());
        assertFalse(watcher.isRunning());
    }

    @Test
    public void stopBeforeAnyFrameRemovesIt() {
        attachedChild();
        AtomicInteger frames = new AtomicInteger();
        PreDrawWatcher watcher = new PreDrawWatcher(child, () -> {
            frames.incrementAndGet();
            return false;
        });
        watcher.start();
        watcher.stop();
        windowObserver.dispatchOnPreDraw();
        assertEquals(0, frames.get());
        assertFalse(watcher.isRegistered());
    }
}
