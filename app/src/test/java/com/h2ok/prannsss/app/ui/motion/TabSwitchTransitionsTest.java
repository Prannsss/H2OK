package com.h2ok.prannsss.app.ui.motion;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.transition.MaterialFadeThrough;
import com.google.android.material.transition.MaterialSharedAxis;
import com.h2ok.prannsss.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * A tab switch must be one short fade through on both screens, wherever the user came from; real
 * push and pop inside a tab keeps the shared axis.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class TabSwitchTransitionsTest {

    /** A screen inside a tab: slides in and out. */
    public static class DetailFragment extends Fragment {
        @Override
        public void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            ScreenTransitions.forDetail(this);
        }
    }

    private FragmentManager fragments() {
        FragmentActivity activity = Robolectric.buildActivity(FragmentActivity.class).get();
        activity.setTheme(R.style.Theme_H2OK);
        activity = Robolectric.buildActivity(FragmentActivity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        return activity.getSupportFragmentManager();
    }

    private static void assertFade(Object transition) {
        assertTrue("fade through, was " + transition, transition instanceof MaterialFadeThrough);
        assertTrue("short", ((MaterialFadeThrough) transition).getDuration() <= 250);
    }

    @Test
    public void theScreenThatLeavesAndTheOneThatArrivesBothFadeThrough() {
        FragmentManager fm = fragments();
        TabSwitchTransitions tabs = new TabSwitchTransitions(fm);
        DetailFragment leaving = new DetailFragment();
        fm.beginTransaction().add(leaving, "leaving").setPrimaryNavigationFragment(leaving)
                .commitNow();
        assertTrue(leaving.getExitTransition() instanceof MaterialSharedAxis);

        tabs.beginSwitch();
        assertFade(leaving.getExitTransition());
        assertFade(leaving.getReturnTransition());

        DetailFragment arriving = new DetailFragment();
        fm.beginTransaction().add(arriving, "arriving").commitNow();
        assertFade(arriving.getEnterTransition());
        assertFade(arriving.getReenterTransition());
        assertFade(arriving.getExitTransition());
        tabs.finishSwitch();
    }

    @Test
    public void afterTheSwitchNewScreensKeepTheSharedAxis() {
        FragmentManager fm = fragments();
        TabSwitchTransitions tabs = new TabSwitchTransitions(fm);
        tabs.beginSwitch();
        tabs.finishSwitch();
        assertFalse(tabs.isSwitching());

        DetailFragment pushed = new DetailFragment();
        fm.beginTransaction().add(pushed, "pushed").commitNow();
        assertTrue("a push inside a tab slides",
                pushed.getEnterTransition() instanceof MaterialSharedAxis);
        assertTrue(pushed.getReturnTransition() instanceof MaterialSharedAxis);
    }
}
