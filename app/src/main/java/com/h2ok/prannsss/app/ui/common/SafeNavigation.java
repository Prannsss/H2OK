package com.h2ok.prannsss.app.ui.common;

import android.os.Bundle;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.FragmentNavigator;
import androidx.navigation.fragment.NavHostFragment;

import java.util.Objects;

/**
 * Navigation that survives a double tap.
 *
 * <p>{@code NavController.navigate(actionId)} throws "navigation action cannot be found from the
 * current destination" when a second tap arrives after the first one already moved on, because the
 * new screen does not have that action. The throw only shows on a phone, where fingers are faster
 * than the fragment transaction. These helpers act only while the controller is still on the
 * fragment that asked, so a repeated tap is ignored instead of crashing or stacking the same
 * screen twice.
 */
public final class SafeNavigation {

    private SafeNavigation() {
    }

    /**
     * Runs an action from a fragment, once.
     *
     * @param from the fragment that was tapped, required
     * @param actionOrDestinationId an action id or a destination id of the graph, required
     * @return true if it navigated, false if the controller had already left {@code from}
     */
    public static boolean navigate(@NonNull Fragment from, @IdRes int actionOrDestinationId) {
        return navigate(from, actionOrDestinationId, null);
    }

    /**
     * Runs an action with arguments from a fragment, once.
     *
     * @param from the fragment that was tapped, required
     * @param actionOrDestinationId an action id or a destination id of the graph, required
     * @param args the arguments, or null for none
     * @return true if it navigated, false if the controller had already left {@code from}
     */
    public static boolean navigate(@NonNull Fragment from, @IdRes int actionOrDestinationId,
            @Nullable Bundle args) {
        return navigate(from, actionOrDestinationId, args, null);
    }

    /**
     * Runs an action with arguments and options from a fragment, once.
     *
     * @param from the fragment that was tapped, required
     * @param actionOrDestinationId an action id or a destination id of the graph, required
     * @param args the arguments, or null for none
     * @param options the navigation options, or null for none
     * @return true if it navigated, false if the controller had already left {@code from}
     */
    public static boolean navigate(@NonNull Fragment from, @IdRes int actionOrDestinationId,
            @Nullable Bundle args, @Nullable NavOptions options) {
        NavController controller = controllerOn(from);
        if (controller == null) {
            return false;
        }
        controller.navigate(actionOrDestinationId, args, options);
        return true;
    }

    /**
     * Goes up from a fragment, once: a second tap on the back arrow must not pop the screen below.
     *
     * @param from the fragment that was tapped, required
     * @return true if it went up, false if the controller had already left {@code from}
     */
    public static boolean navigateUp(@NonNull Fragment from) {
        NavController controller = controllerOn(from);
        return controller != null && controller.navigateUp();
    }

    /**
     * Pops the back stack from a fragment, once.
     *
     * @param from the fragment that was tapped, required
     * @return true if it popped, false if the controller had already left {@code from}
     */
    public static boolean popBackStack(@NonNull Fragment from) {
        NavController controller = controllerOn(from);
        return controller != null && controller.popBackStack();
    }

    /**
     * Tells whether a destination is the screen of the given fragment.
     *
     * @param destination the controller's current destination, or null
     * @param fragment the fragment, required
     * @return true if the destination is a fragment destination with the fragment's class
     */
    static boolean isScreenOf(@Nullable NavDestination destination, @NonNull Fragment fragment) {
        return destination instanceof FragmentNavigator.Destination
                && ((FragmentNavigator.Destination) destination).getClassName()
                        .equals(fragment.getClass().getName());
    }

    @Nullable
    private static NavController controllerOn(@NonNull Fragment from) {
        Objects.requireNonNull(from, "from");
        if (!from.isAdded()) {
            return null;
        }
        NavController controller = NavHostFragment.findNavController(from);
        return isScreenOf(controller.getCurrentDestination(), from) ? controller : null;
    }
}
