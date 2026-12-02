package com.h2ok.prannsss.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Bundle;

import androidx.navigation.NavAction;
import androidx.navigation.NavArgument;
import androidx.navigation.NavDestination;
import androidx.navigation.NavGraph;
import androidx.navigation.NavType;
import androidx.navigation.testing.TestNavHostController;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.h2ok.prannsss.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Tries every navigation action from every screen that can reach it, on the real graphs.
 *
 * <p>An action declared on a parent graph is offered to every screen below it, but navigating can
 * still crash on the phone when its target sits inside a sibling nested graph ("destination ...
 * cannot be found from the current destination"). The tracking crash from Home came from exactly
 * that, and no click test covered the path. This test walks all destinations instead of clicks.
 */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 36)
public class NavigationGraphTest {

    private static final String ACTION_TAG = "<action";
    private static final String ID_ATTR = "android:id=\"@+id/";

    @Test
    public void everyBuyerActionNavigatesFromEveryScreenThatOffersIt() throws Exception {
        assertAllActionsNavigate(R.navigation.nav_buyer);
    }

    @Test
    public void everyOwnerActionNavigatesFromEveryScreenThatOffersIt() throws Exception {
        assertAllActionsNavigate(R.navigation.nav_owner);
    }

    @Test
    public void everySignInActionNavigatesFromEveryScreenThatOffersIt() throws Exception {
        assertAllActionsNavigate(R.navigation.nav_auth);
    }

    private static void assertAllActionsNavigate(int graphRes) throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        TestNavHostController probe = new TestNavHostController(context);
        probe.setGraph(graphRes);
        NavGraph root = probe.getGraph();

        List<NavDestination> screens = new ArrayList<>();
        collectScreens(root, screens);
        assertFalse("graph has no screens", screens.isEmpty());

        List<Integer> actionIds = allActionIds();
        List<String> problems = new ArrayList<>();
        int tried = 0;
        for (NavDestination screen : screens) {
            for (int actionId : actionIds) {
                NavAction action = screen.getAction(actionId);
                if (action == null) {
                    continue;
                }
                tried++;
                TestNavHostController controller = new TestNavHostController(context);
                controller.setGraph(graphRes);
                controller.setCurrentDestination(screen.getId(), dummyArgs(screen));
                NavDestination target = find(root, action.getDestinationId());
                Bundle args = target == null ? new Bundle() : dummyArgs(startOf(target));
                try {
                    controller.navigate(actionId, args);
                } catch (RuntimeException e) {
                    problems.add(name(context, screen.getId()) + " --"
                            + name(context, actionId) + "--> " + e.getMessage());
                }
            }
        }
        assertTrue("no actions were tried", tried > 0);
        assertTrue("Navigation that would crash on the phone:\n" + String.join("\n", problems),
                problems.isEmpty());
    }

    private static void collectScreens(NavGraph graph, List<NavDestination> out) {
        for (NavDestination node : graph) {
            if (node instanceof NavGraph) {
                collectScreens((NavGraph) node, out);
            } else {
                out.add(node);
            }
        }
    }

    private static NavDestination find(NavGraph graph, int id) {
        for (NavDestination node : graph) {
            if (node.getId() == id) {
                return node;
            }
            if (node instanceof NavGraph) {
                NavDestination found = find((NavGraph) node, id);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static NavDestination startOf(NavDestination destination) {
        NavDestination current = destination;
        while (current instanceof NavGraph) {
            NavGraph graph = (NavGraph) current;
            current = graph.findNode(graph.getStartDestinationId());
        }
        return current;
    }

    /** Values for every required argument, so only real navigation problems fail. */
    private static Bundle dummyArgs(NavDestination destination) {
        Bundle bundle = new Bundle();
        for (Map.Entry<String, NavArgument> entry : destination.getArguments().entrySet()) {
            NavArgument argument = entry.getValue();
            if (argument.isDefaultValuePresent()) {
                continue;
            }
            NavType<?> type = argument.getType();
            String key = entry.getKey();
            if (type == NavType.StringType) {
                bundle.putString(key, "x");
            } else if (type == NavType.BoolType) {
                bundle.putBoolean(key, false);
            } else if (type == NavType.IntType || type == NavType.ReferenceType) {
                bundle.putInt(key, 0);
            } else if (type == NavType.LongType) {
                bundle.putLong(key, 0L);
            } else {
                throw new AssertionError("add a dummy value for " + type.getName() + " ("
                        + key + ")");
            }
        }
        return bundle;
    }

    /** Every action id declared in the navigation XML files. */
    private static List<Integer> allActionIds() throws IOException, ReflectiveOperationException {
        Path dir = Paths.get("src/main/res/navigation");
        assertTrue("run from the app module: " + dir.toAbsolutePath(), Files.isDirectory(dir));
        TreeSet<String> names = new TreeSet<>();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".xml"))::iterator) {
                String xml = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                int at = xml.indexOf(ACTION_TAG);
                while (at >= 0) {
                    int end = xml.indexOf('>', at);
                    int idAt = xml.indexOf(ID_ATTR, at);
                    if (idAt >= 0 && idAt < end) {
                        int start = idAt + ID_ATTR.length();
                        names.add(xml.substring(start, xml.indexOf('"', start)));
                    }
                    at = xml.indexOf(ACTION_TAG, end);
                }
            }
        }
        List<Integer> ids = new ArrayList<>();
        for (String name : names) {
            ids.add(R.id.class.getField(name).getInt(null));
        }
        return ids;
    }

    private static String name(Context context, int id) {
        return context.getResources().getResourceEntryName(id);
    }
}
