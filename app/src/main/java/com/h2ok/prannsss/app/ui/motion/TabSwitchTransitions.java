package com.h2ok.prannsss.app.ui.motion;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MenuItem;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.NavGraph;
import androidx.navigation.ui.NavigationUI;

import com.google.android.material.navigation.NavigationBarView;

import java.util.Objects;

/**
 * Wires a bottom navigation bar to a {@link NavController} and makes every tab switch use one
 * short fade through on both screens.
 *
 * <p>Screens set their transition when they are created: a detail screen slides (shared axis), a
 * tab root fades. Leaving a detail screen by a tab tap would then run a slide on the way out and a
 * fade on the way in, over two full screens. While a tab switch is in flight this class gives the
 * screen that leaves and the screen that arrives the same short fade through
 * ({@link ScreenTransitions#forTabSwitch}); shared axis stays for real push and pop inside a tab.
 *
 * <p>It also makes a tap on the tab that is already selected pop back to that tab's first screen,
 * which is the only way back to it from a screen that belongs to no tab (a receipt, an order).
 */
public final class TabSwitchTransitions {

    /** Safety net: how long a switch may stay marked when navigation turned out to be a no-op. */
    private static final long MAX_SWITCH_MILLIS = 1000L;

    private final FragmentManager fragments;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable finish = this::finishSwitch;
    private boolean switching;

    /**
     * Creates the helper for a navigation host.
     *
     * @param fragments the child fragment manager of the navigation host fragment
     */
    public TabSwitchTransitions(@NonNull FragmentManager fragments) {
        this.fragments = Objects.requireNonNull(fragments, "fragments");
        fragments.registerFragmentLifecycleCallbacks(
                new FragmentManager.FragmentLifecycleCallbacks() {
                    @Override
                    public void onFragmentCreated(@NonNull FragmentManager fm, @NonNull Fragment f,
                            @Nullable Bundle savedInstanceState) {
                        if (switching) {
                            ScreenTransitions.forTabSwitch(f);
                        }
                    }
                }, false);
    }

    /**
     * Connects a bottom bar to a controller: the standard tab navigation with saved back stacks,
     * the fade through while switching and pop-to-root on reselect.
     *
     * @param bar the bottom navigation bar
     * @param controller the controller of the host that {@code fragments} belongs to
     * @param fragments the child fragment manager of the navigation host fragment
     * @return the helper, only needed by tests
     */
    @NonNull
    public static TabSwitchTransitions setUp(@NonNull NavigationBarView bar,
            @NonNull NavController controller, @NonNull FragmentManager fragments) {
        Objects.requireNonNull(bar, "bar");
        Objects.requireNonNull(controller, "controller");
        TabSwitchTransitions tabs = new TabSwitchTransitions(fragments);
        // Sets the listeners that keep the bar's selection in step with the destination.
        NavigationUI.setupWithNavController(bar, controller);
        bar.setOnItemSelectedListener(item -> {
            tabs.beginSwitch();
            boolean handled = NavigationUI.onNavDestinationSelected(item, controller);
            if (!handled) {
                tabs.finishSwitch();
            }
            return handled;
        });
        bar.setOnItemReselectedListener(item -> popToTabRoot(controller, item));
        controller.addOnDestinationChangedListener((c, destination, arguments) -> {
            // The fragment transaction was queued before this call, so it runs before this does.
            tabs.handler.post(tabs.finish);
        });
        return tabs;
    }

    /**
     * Marks a tab switch as started: the screen on show gets the fade through as its exit, and
     * every screen created until {@link #finishSwitch()} gets it as its entrance.
     */
    public void beginSwitch() {
        switching = true;
        handler.removeCallbacks(finish);
        handler.postDelayed(finish, MAX_SWITCH_MILLIS);
        Fragment current = fragments.getPrimaryNavigationFragment();
        if (current != null && current.isAdded()) {
            ScreenTransitions.forTabSwitch(current);
        }
    }

    /** Ends the switch: screens created from now on use their own transitions again. */
    public void finishSwitch() {
        switching = false;
        handler.removeCallbacks(finish);
    }

    /** Tells whether a tab switch is in flight, for tests. */
    public boolean isSwitching() {
        return switching;
    }

    private static void popToTabRoot(@NonNull NavController controller, @NonNull MenuItem item) {
        NavDestination node = controller.getGraph().findNode(item.getItemId());
        int rootId = node instanceof NavGraph
                ? ((NavGraph) node).getStartDestinationId() : item.getItemId();
        controller.popBackStack(rootId, false);
    }
}
