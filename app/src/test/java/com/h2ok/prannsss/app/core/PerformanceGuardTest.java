package com.h2ok.prannsss.app.core;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Source and layout scans for the slow-screen findings of the Stage 8c performance audit, so a
 * fix cannot be undone quietly. Run from the app module, like the other guard tests.
 */
public class PerformanceGuardTest {

    private static final Path JAVA = Paths.get("src/main/java/com/h2ok/prannsss/app");
    private static final Path LAYOUTS = Paths.get("src/main/res/layout");

    /**
     * Screens that still show a short, bounded list inside a scrolling page (a list inside a
     * NestedScrollView inflates every row and never recycles). Each is limited by the data
     * itself: addresses of one buyer, at most 50 orders or 50 movements, two short buyer
     * histories, the picker sheet. A long list must use a RecyclerView with the page content
     * above it in a scrolling app bar, like the Customers tab.
     */
    private static final Set<String> BOUNDED_LISTS_IN_SCROLL = Set.of(
            "fragment_buyer_credit_history.xml",
            "fragment_buyer_profile.xml",
            "fragment_customer_profile.xml",
            "fragment_inventory_item.xml",
            "sheet_customer_picker.xml");

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static List<Path> files(Path root, String suffix) throws IOException {
        assertTrue("run from the app module: " + root.toAbsolutePath(), Files.isDirectory(root));
        try (Stream<Path> walk = Files.walk(root)) {
            return walk.filter(p -> p.toString().endsWith(suffix)).collect(Collectors.toList());
        }
    }

    @Test
    public void noLongListSitsInsideAScrollingPage() throws IOException {
        List<String> problems = new ArrayList<>();
        for (Path file : files(LAYOUTS, ".xml")) {
            String text = read(file);
            boolean scroll = text.contains("<androidx.core.widget.NestedScrollView")
                    || text.contains("<ScrollView");
            boolean list = text.contains("<androidx.recyclerview.widget.RecyclerView");
            String name = file.getFileName().toString();
            if (scroll && list && !BOUNDED_LISTS_IN_SCROLL.contains(name)) {
                problems.add(name + " puts a RecyclerView inside a scroll view");
            }
        }
        assertTrue("A RecyclerView in a scroll view inflates every row on the main thread. Put the"
                + " content above the list in a scrolling AppBarLayout instead:\n"
                + String.join("\n", problems), problems.isEmpty());
    }

    @Test
    public void theAllowedExceptionsStillExist() throws IOException {
        List<String> names = new ArrayList<>();
        for (Path file : files(LAYOUTS, ".xml")) {
            String text = read(file);
            if (text.contains("<androidx.core.widget.NestedScrollView")
                    && text.contains("<androidx.recyclerview.widget.RecyclerView")) {
                names.add(file.getFileName().toString());
            }
        }
        List<String> stale = new ArrayList<>();
        for (String allowed : BOUNDED_LISTS_IN_SCROLL) {
            if (!names.contains(allowed)) {
                stale.add(allowed);
            }
        }
        assertTrue("Remove from the allowed list, it no longer has the pattern: " + stale,
                stale.isEmpty());
    }

    @Test
    public void bottomBarsAreWiredThroughTabSwitchTransitions() throws IOException {
        for (String shell : new String[] {"ui/owner/OwnerActivity.java", "ui/buyer/BuyerActivity.java"}) {
            String text = read(JAVA.resolve(shell));
            assertTrue(shell + " must wire the bar with TabSwitchTransitions.setUp (one short fade"
                    + " through on both screens, pop to root on reselect)",
                    text.contains("TabSwitchTransitions.setUp("));
            assertTrue(shell + " must not call NavigationUI.setupWithNavController itself",
                    !text.contains("NavigationUI.setupWithNavController"));
        }
    }

    @Test
    public void preDrawListenersAreOnlyAddedThroughTheSafeWatcherOrTheNavigationBar()
            throws IOException {
        List<String> problems = new ArrayList<>();
        for (Path file : files(JAVA, ".java")) {
            String name = file.getFileName().toString();
            if (name.equals("PreDrawWatcher.java") || name.equals("PillNavigationBar.java")) {
                continue;
            }
            if (read(file).contains("addOnPreDrawListener")) {
                problems.add(name);
            }
        }
        assertTrue("A pre-draw listener removed through a detached view's observer stays on the"
                + " window forever. Use ui/motion/PreDrawWatcher: " + problems, problems.isEmpty());
    }

    @Test
    public void everyViewModelThatObservesForeverReleasesItInOnCleared() throws IOException {
        List<String> problems = new ArrayList<>();
        for (Path file : files(JAVA.resolve("ui"), ".java")) {
            String text = read(file);
            if (text.contains("observeForever(") && text.contains("extends ViewModel")) {
                if (!text.contains("onCleared()") || !text.contains("removeObserver(")) {
                    problems.add(file.getFileName().toString());
                }
            }
        }
        assertTrue("A view model that observes forever must remove the observer in onCleared: "
                + problems, problems.isEmpty());
    }

    @Test
    public void listViewModelsFollowTheirSourceOnlyWhileTheScreenIsShown() throws IOException {
        for (String model : new String[] {
                "ui/owner/customers/CustomersViewModel.java",
                "ui/owner/customers/UtangLedgerViewModel.java",
                "ui/owner/inventory/InventoryListViewModel.java",
                "ui/owner/maintenance/MaintenanceViewModel.java",
                "ui/owner/expenses/ExpensesViewModel.java",
                "ui/owner/counter/CounterViewModel.java"}) {
            String text = read(JAVA.resolve(model));
            assertTrue(model + " must implement ScreenVisibility", text.contains("ScreenVisibility"));
            assertTrue(model + " must use PausableSource, not a bare observeForever",
                    text.contains("PausableSource") && !text.contains("observeForever("));
        }
        for (String fragment : new String[] {
                "ui/owner/customers/CustomersFragment.java",
                "ui/owner/customers/UtangLedgerFragment.java",
                "ui/owner/inventory/InventoryListFragment.java",
                "ui/owner/maintenance/MaintenanceFragment.java",
                "ui/owner/expenses/ExpensesFragment.java",
                "ui/owner/counter/CounterFragment.java"}) {
            assertTrue(fragment + " must bind ScreenVisibility to its view lifecycle",
                    read(JAVA.resolve(fragment)).contains("ScreenVisibility.bind("));
        }
    }

    @Test
    public void snapshotListsAreConvertedOffTheMainThread() throws IOException {
        String text = read(JAVA.resolve("data/firebase/QueryLiveData.java"));
        assertTrue("QueryLiveData must convert through OrderedDelivery",
                text.contains("OrderedDelivery") && text.contains("delivery.submit("));
    }

    @Test
    public void debugBuildsRunStrictModeThatOnlyLogs() throws IOException {
        String app = read(JAVA.resolve("H2OkApp.java"));
        assertTrue(app.contains("BuildConfig.DEBUG") && app.contains("DebugStrictMode.enable()"));
        String strict = read(JAVA.resolve("DebugStrictMode.java"));
        assertTrue(strict.contains("penaltyLog()"));
        assertTrue("StrictMode here must only log", !strict.contains("penaltyDeath")
                && !strict.contains("penaltyDialog"));
    }
}
