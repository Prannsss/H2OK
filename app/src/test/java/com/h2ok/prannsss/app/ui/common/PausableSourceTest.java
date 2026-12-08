package com.h2ok.prannsss.app.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.lifecycle.MutableLiveData;

import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** A view model's source must let go of its listener while the screen is out of sight. */
public class PausableSourceTest {

    private static final class Owner implements LifecycleOwner {
        private final LifecycleRegistry registry = LifecycleRegistry.createUnsafe(this);

        @Override
        public Lifecycle getLifecycle() {
            return registry;
        }
    }

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    @Test
    public void followsTheSourceUntilPausedThenCatchesUpOnResume() {
        MutableLiveData<String> live = new MutableLiveData<>();
        List<String> seen = new ArrayList<>();
        PausableSource<String> source = new PausableSource<>(seen::add);

        source.attach(live);
        assertTrue(live.hasActiveObservers());
        live.setValue("a");

        source.pause();
        assertFalse("a hidden screen must not keep the data source alive",
                live.hasActiveObservers());
        live.setValue("b");
        live.setValue("c");
        assertEquals(List.of("a"), seen);

        source.resume();
        assertTrue(live.hasActiveObservers());
        assertEquals("the latest value arrives on resume", List.of("a", "c"), seen);
    }

    @Test
    public void attachingWhilePausedWaitsForResume() {
        MutableLiveData<String> live = new MutableLiveData<>("x");
        List<String> seen = new ArrayList<>();
        PausableSource<String> source = new PausableSource<>(seen::add);

        source.pause();
        source.attach(live);
        assertFalse(live.hasActiveObservers());
        assertTrue(seen.isEmpty());

        source.resume();
        assertEquals(List.of("x"), seen);
    }

    @Test
    public void detachLeavesNothingBehindAndSwitchingSourcesReleasesTheOldOne() {
        MutableLiveData<String> first = new MutableLiveData<>();
        MutableLiveData<String> second = new MutableLiveData<>();
        PausableSource<String> source = new PausableSource<>(s -> { });

        source.attach(first);
        source.attach(second);
        assertFalse(first.hasActiveObservers());
        assertTrue(second.hasActiveObservers());

        source.detach();
        assertFalse(second.hasActiveObservers());
        assertFalse(source.isObserving());

        source.resume();
        source.pause();
        source.resume();
        assertFalse("nothing to resume after detach", second.hasActiveObservers());
    }

    @Test
    public void pauseAndResumeAreIdempotent() {
        MutableLiveData<String> live = new MutableLiveData<>("v");
        List<String> seen = new ArrayList<>();
        PausableSource<String> source = new PausableSource<>(seen::add);
        source.attach(live);

        source.resume();
        source.pause();
        source.pause();
        source.resume();
        source.resume();

        assertEquals(List.of("v", "v"), seen);
        assertTrue(live.hasActiveObservers());
    }

    @Test
    public void bindingFollowsStartAndStopOfTheScreen() {
        MutableLiveData<String> live = new MutableLiveData<>();
        PausableSource<String> source = new PausableSource<>(s -> { });
        source.attach(live);
        ScreenVisibility target = new ScreenVisibility() {
            @Override
            public void onScreenShown() {
                source.resume();
            }

            @Override
            public void onScreenHidden() {
                source.pause();
            }
        };
        Owner owner = new Owner();
        LifecycleRegistry registry = owner.registry;
        ScreenVisibility.bind(owner, target);

        registry.setCurrentState(Lifecycle.State.STARTED);
        assertTrue(live.hasActiveObservers());
        registry.setCurrentState(Lifecycle.State.CREATED);
        assertFalse("stopping the screen releases the listener", live.hasActiveObservers());
        registry.setCurrentState(Lifecycle.State.RESUMED);
        assertTrue(live.hasActiveObservers());
    }
}
