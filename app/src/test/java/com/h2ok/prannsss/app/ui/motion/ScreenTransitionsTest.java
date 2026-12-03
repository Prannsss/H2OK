package com.h2ok.prannsss.app.ui.motion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import com.google.android.material.transition.MaterialFadeThrough;
import com.google.android.material.transition.MaterialSharedAxis;
import com.h2ok.prannsss.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ScreenTransitionsTest {

    /** Applies the helper in onCreate, the way real fragments will. */
    public static class DetailFragment extends Fragment {
        @Override
        public void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            ScreenTransitions.forDetail(this);
        }
    }

    /** Applies the tab helper in onCreate. */
    public static class TabFragment extends Fragment {
        @Override
        public void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            ScreenTransitions.forTab(this);
        }
    }

    private static <T extends Fragment> T host(T fragment) {
        ActivityController<FragmentActivity> controller =
                Robolectric.buildActivity(FragmentActivity.class);
        controller.get().setTheme(R.style.Theme_H2OK);
        FragmentActivity activity = controller.setup().get();
        activity.getSupportFragmentManager().beginTransaction().add(fragment, "f").commitNow();
        return fragment;
    }

    private static void assertAxis(Object transition, boolean forward) {
        assertTrue("shared axis, was " + transition, transition instanceof MaterialSharedAxis);
        MaterialSharedAxis axis = (MaterialSharedAxis) transition;
        assertEquals(MaterialSharedAxis.X, axis.getAxis());
        assertEquals(forward, axis.isForward());
        assertTrue("short", axis.getDuration() > 0 && axis.getDuration() <= 400);
    }

    @Test
    public void detailUsesSharedAxisXForwardAndBack() {
        DetailFragment fragment = host(new DetailFragment());
        assertAxis(fragment.getEnterTransition(), true);
        assertAxis(fragment.getExitTransition(), true);
        assertAxis(fragment.getReturnTransition(), false);
        assertAxis(fragment.getReenterTransition(), false);
    }

    @Test
    public void tabsFadeThrough() {
        TabFragment fragment = host(new TabFragment());
        for (Object transition : new Object[] {fragment.getEnterTransition(),
                fragment.getExitTransition(), fragment.getReturnTransition(),
                fragment.getReenterTransition()}) {
            assertTrue("fade through, was " + transition,
                    transition instanceof MaterialFadeThrough);
            assertTrue(((MaterialFadeThrough) transition).getDuration() <= 400);
        }
    }
}
