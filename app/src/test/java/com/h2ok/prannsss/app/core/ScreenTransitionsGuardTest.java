package com.h2ok.prannsss.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.Menu;

import androidx.appcompat.view.SupportMenuInflater;
import androidx.appcompat.view.menu.MenuBuilder;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentHostCallback;
import androidx.navigation.NavDestination;
import androidx.navigation.NavGraph;
import androidx.navigation.fragment.FragmentNavigator;
import androidx.navigation.testing.TestNavHostController;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.transition.MaterialFadeThrough;
import com.google.android.material.transition.MaterialSharedAxis;
import com.h2ok.prannsss.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Walks the real navigation graphs and checks that every screen sets its Material transition in
 * {@code onCreate}: bottom navigation tab roots fade through, every other screen uses the shared
 * axis. A new screen without a transition, or a tab with the wrong kind, fails the build.
 *
 * <p>The fragments are created with their no-argument constructor and given a bare host (a
 * context only), so no Hilt graph is needed. {@code onCreate} is then called directly. A few
 * screens do more in {@code onCreate} than the transition (for example the notification prompt);
 * that extra work may fail without a real activity, so a failure after the transition was set is
 * ignored, while a failure before it still fails the test.
 */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 36)
public class ScreenTransitionsGuardTest {

    @Test
    public void ownerScreensHaveTheRightTransition() throws Exception {
        assertGraph(R.navigation.nav_owner, R.menu.menu_owner_bottom_nav);
    }

    @Test
    public void buyerScreensHaveTheRightTransition() throws Exception {
        assertGraph(R.navigation.nav_buyer, R.menu.menu_buyer_bottom);
    }

    @Test
    public void signInScreensHaveTheRightTransition() throws Exception {
        assertGraph(R.navigation.nav_auth, 0);
    }

    private static void assertGraph(int graphRes, int menuRes) throws Exception {
        Context app = ApplicationProvider.getApplicationContext();
        Context themed = new ContextThemeWrapper(app, R.style.Theme_H2OK);
        TestNavHostController controller = new TestNavHostController(app);
        controller.setGraph(graphRes);
        NavGraph root = controller.getGraph();

        Set<Integer> tabIds = new HashSet<>();
        if (menuRes != 0) {
            Menu menu = new MenuBuilder(app);
            new SupportMenuInflater(app).inflate(menuRes, menu);
            for (int i = 0; i < menu.size(); i++) {
                NavDestination tab = startOf(root.findNode(menu.getItem(i).getItemId()));
                assertNotNull("menu item without a destination", tab);
                tabIds.add(tab.getId());
            }
            assertFalse("menu has no tabs", tabIds.isEmpty());
        }

        List<NavDestination> screens = new ArrayList<>();
        collect(root, screens);
        assertFalse("graph has no screens", screens.isEmpty());

        List<String> problems = new ArrayList<>();
        for (NavDestination screen : screens) {
            if (!(screen instanceof FragmentNavigator.Destination)) {
                continue;
            }
            String className = ((FragmentNavigator.Destination) screen).getClassName();
            boolean tab = tabIds.contains(screen.getId());
            Fragment fragment = create(className, themed);
            Object enter = fragment.getEnterTransition();
            if (enter == null) {
                problems.add(className + " has no enter transition");
            } else if (tab && !(enter instanceof MaterialFadeThrough)) {
                problems.add(className + " is a tab and must use ScreenTransitions.forTab");
            } else if (!tab && !(enter instanceof MaterialSharedAxis)) {
                problems.add(className + " must use ScreenTransitions.forDetail");
            }
        }
        assertTrue("Screens with a missing or wrong transition:\n" + String.join("\n", problems),
                problems.isEmpty());
    }

    private static Fragment create(String className, Context context) throws Exception {
        Fragment fragment = (Fragment) Class.forName(className).getDeclaredConstructor()
                .newInstance();
        FragmentHostCallback<Object> host = new FragmentHostCallback<Object>(null, context,
                new Handler(Looper.getMainLooper()), 0) {
            @Override
            public Object onGetHost() {
                return null;
            }
        };
        Field hostField = Fragment.class.getDeclaredField("mHost");
        hostField.setAccessible(true);
        hostField.set(fragment, host);
        try {
            fragment.onCreate(null);
        } catch (RuntimeException e) {
            // Extra onCreate work that needs a real activity; the transition comes first.
            if (fragment.getEnterTransition() == null) {
                throw e;
            }
        }
        return fragment;
    }

    private static NavDestination startOf(NavDestination destination) {
        NavDestination current = destination;
        while (current instanceof NavGraph) {
            NavGraph graph = (NavGraph) current;
            current = graph.findNode(graph.getStartDestinationId());
        }
        return current;
    }

    private static void collect(NavGraph graph, List<NavDestination> out) {
        for (NavDestination node : graph) {
            if (node instanceof NavGraph) {
                collect((NavGraph) node, out);
            } else {
                out.add(node);
            }
        }
    }
}
