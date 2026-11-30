package com.h2ok.prannsss.app.ui.owner.catalog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Tests the order reported by the catalog list when a row is moved one place. */
@RunWith(RobolectricTestRunner.class)
public class CatalogListAdapterTest {

    @Test
    public void moveDownReportsTheNewOrder() {
        CatalogListAdapter adapter = adapterWith("a", "b", "c");
        List<List<String>> reported = recordOrders(adapter);

        adapter.moveRowBy(0, 1);

        assertEquals(Arrays.asList(Arrays.asList("b", "a", "c")), reported);
        assertEquals(Arrays.asList("b", "a", "c"), adapter.ids());
    }

    @Test
    public void moveUpReportsTheNewOrder() {
        CatalogListAdapter adapter = adapterWith("a", "b", "c");
        List<List<String>> reported = recordOrders(adapter);

        adapter.moveRowBy(2, -1);

        assertEquals(Arrays.asList(Arrays.asList("a", "c", "b")), reported);
    }

    @Test
    public void firstRowCannotMoveUp() {
        CatalogListAdapter adapter = adapterWith("a", "b");
        List<List<String>> reported = recordOrders(adapter);

        adapter.moveRowBy(0, -1);

        assertTrue(reported.isEmpty());
        assertEquals(Arrays.asList("a", "b"), adapter.ids());
    }

    @Test
    public void lastRowCannotMoveDown() {
        CatalogListAdapter adapter = adapterWith("a", "b");
        List<List<String>> reported = recordOrders(adapter);

        adapter.moveRowBy(1, 1);

        assertTrue(reported.isEmpty());
        assertEquals(Arrays.asList("a", "b"), adapter.ids());
    }

    @Test
    public void movingTwiceReportsEachStep() {
        CatalogListAdapter adapter = adapterWith("a", "b", "c");
        List<List<String>> reported = recordOrders(adapter);

        adapter.moveRowBy(0, 1);
        adapter.moveRowBy(1, 1);

        assertEquals(Arrays.asList("b", "c", "a"), adapter.ids());
        assertEquals(2, reported.size());
        assertEquals(Arrays.asList("b", "c", "a"), reported.get(1));
    }

    private static CatalogListAdapter adapterWith(String... ids) {
        CatalogListAdapter adapter = new CatalogListAdapter();
        List<CatalogRow> rows = new ArrayList<>();
        for (String id : ids) {
            rows.add(new CatalogRow(id, id, "", true));
        }
        adapter.submitRows(rows);
        return adapter;
    }

    private static List<List<String>> recordOrders(CatalogListAdapter adapter) {
        List<List<String>> reported = new ArrayList<>();
        adapter.setOnOrderChangedListener(reported::add);
        return reported;
    }
}
