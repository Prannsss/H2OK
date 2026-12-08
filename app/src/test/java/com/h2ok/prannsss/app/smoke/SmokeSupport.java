package com.h2ok.prannsss.app.smoke;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
import android.view.View;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.RecyclerView;

import java.time.Duration;

/** Taps, back presses and destination checks shared by the end-to-end smoke tests. */
final class SmokeSupport {

    private static final Duration SETTLE = Duration.ofMillis(600);

    private SmokeSupport() {
    }

    /** Lets posted work, fragment transactions and short animations finish. */
    static void settle() {
        shadowOf(Looper.getMainLooper()).idleFor(SETTLE);
    }

    static NavController controller(@NonNull Activity activity, @IdRes int hostId) {
        return Navigation.findNavController(activity, hostId);
    }

    static int destinationId(@NonNull NavController controller) {
        NavDestination current = controller.getCurrentDestination();
        assertNotNull("no current destination", current);
        return current.getId();
    }

    static String name(@NonNull Activity activity, int id) {
        return activity.getResources().getResourceEntryName(id);
    }

    /** Asserts the controller is on the given destination, naming both in the failure message. */
    static void assertAt(@NonNull Activity activity, @NonNull NavController controller,
            @IdRes int expected) {
        settle();
        int actual = destinationId(controller);
        assertEquals("expected " + name(activity, expected) + " but was " + name(activity, actual),
                expected, actual);
    }

    /** Clicks a view in the visible screen and lets the navigation finish. */
    static void tap(@NonNull Activity activity, @IdRes int viewId) {
        View view = activity.findViewById(viewId);
        assertNotNull("view not found: " + name(activity, viewId), view);
        view.performClick();
        settle();
    }

    /** Presses the system Back key. */
    static void back(@NonNull AppCompatActivity activity) {
        activity.getOnBackPressedDispatcher().onBackPressed();
        settle();
    }

    /** The fragment the nav host currently shows. */
    static Fragment current(@NonNull AppCompatActivity activity, @IdRes int hostId) {
        Fragment host = activity.getSupportFragmentManager().findFragmentById(hostId);
        assertNotNull("nav host missing", host);
        Fragment screen = host.getChildFragmentManager().getPrimaryNavigationFragment();
        assertNotNull("no fragment on screen", screen);
        return screen;
    }

    /** Lays the list out at the window size and clicks the first row that has something to tap. */
    static void tapFirstRow(@NonNull Activity activity, @NonNull RecyclerView list) {
        int width = list.getWidth() > 0 ? list.getWidth() : activity.getResources().getDisplayMetrics().widthPixels;
        int height = list.getHeight() > 0 ? list.getHeight() : activity.getResources().getDisplayMetrics().heightPixels;
        list.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, width, height);
        int rows = list.getAdapter() == null ? 0 : list.getAdapter().getItemCount();
        for (int position = 0; position < rows; position++) {
            RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(position);
            View target = holder == null ? null : firstClickable(holder.itemView);
            if (target != null) {
                target.performClick();
                settle();
                return;
            }
        }
        throw new AssertionError("no row to tap among " + rows + " rows");
    }

    /** The row itself if it is clickable, else the first clickable view inside it (a card). */
    private static View firstClickable(View view) {
        if (view.isClickable()) {
            return view;
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = firstClickable(group.getChildAt(i));
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /** Taps the back arrow of a toolbar twice in a row, as a fast double tap does. */
    static void tapNavigationIconTwice(@NonNull androidx.appcompat.widget.Toolbar toolbar) {
        View icon = null;
        for (int i = 0; i < toolbar.getChildCount(); i++) {
            if (toolbar.getChildAt(i) instanceof android.widget.ImageButton) {
                icon = toolbar.getChildAt(i);
            }
        }
        assertNotNull("the toolbar has no back arrow", icon);
        icon.performClick();
        icon.performClick();
        settle();
    }
}
