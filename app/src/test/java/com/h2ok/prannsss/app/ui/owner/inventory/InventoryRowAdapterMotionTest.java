package com.h2ok.prannsss.app.ui.owner.inventory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.ContextThemeWrapper;
import android.widget.FrameLayout;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.StockLevel;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.ui.motion.AnimatorScale;
import com.h2ok.prannsss.app.ui.motion.MeterProbe;
import com.h2ok.prannsss.app.ui.owner.dashboard.DashboardFixtures;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class InventoryRowAdapterMotionTest {

    private static final int PERCENT_TO_SHOWN = 100;

    private Activity activity;
    private FrameLayout root;
    private InventoryRowAdapter adapter;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        AnimatorScale.set(activity, 1f);
        ContextThemeWrapper themed = new ContextThemeWrapper(activity, R.style.Theme_H2OK);
        root = new FrameLayout(themed);
        activity.setContentView(root);
        adapter = new InventoryRowAdapter(null);
    }

    @After
    public void restoreScale() {
        AnimatorScale.reset();
    }

    private InventoryRowAdapter.RowViewHolder attachedHolder() {
        InventoryRowAdapter.RowViewHolder holder = adapter.onCreateViewHolder(root, 0);
        root.addView(holder.itemView, 600, 300);
        Robolectric.flushForegroundThreadScheduler();
        return holder;
    }

    private static InventoryItem item(String id, long onHand) {
        return DashboardFixtures.item(id, "Caps " + id, onHand, 20);
    }

    private static com.google.android.material.progressindicator.LinearProgressIndicator bar(
            InventoryRowAdapter.RowViewHolder holder) {
        return holder.itemView.findViewById(R.id.inventoryRowBar);
    }

    @Test
    public void aRowGrowsFromFlatWhenItFirstShowsAnItem() {
        InventoryRowAdapter.RowViewHolder holder = attachedHolder();
        InventoryItem caps = item("caps", 30);

        holder.bind(caps);

        assertEquals(0, MeterProbe.shown(bar(holder)));
        MeterProbe.settle();
        assertEquals(StockLevel.fillPercent(caps) * PERCENT_TO_SHOWN, MeterProbe.shown(bar(holder)));
    }

    @Test
    public void aRefreshOfTheSameItemJumpsWithoutGrowingAgain() {
        InventoryRowAdapter.RowViewHolder holder = attachedHolder();
        holder.bind(item("caps", 30));
        MeterProbe.settle();

        InventoryItem restocked = item("caps", 60);
        holder.bind(restocked);

        assertNotEquals(StockLevel.fillPercent(item("caps", 30)), StockLevel.fillPercent(restocked));
        assertEquals("no re-grow and no glide", StockLevel.fillPercent(restocked) * PERCENT_TO_SHOWN,
                MeterProbe.shown(bar(holder)));
    }

    @Test
    public void aDifferentItemInTheSameRowGrowsFromFlat() {
        InventoryRowAdapter.RowViewHolder holder = attachedHolder();
        holder.bind(item("caps", 30));
        MeterProbe.settle();
        assertTrue(MeterProbe.shown(bar(holder)) > 0);

        InventoryItem seals = item("seals", 50);
        holder.bind(seals);

        assertEquals("grows from zero, not from the old fill", 0, MeterProbe.shown(bar(holder)));
        MeterProbe.settle();
        assertEquals(StockLevel.fillPercent(seals) * PERCENT_TO_SHOWN, MeterProbe.shown(bar(holder)));
    }

    @Test
    public void recyclingStopsTheFillAndTheNextBindGrowsAgain() {
        InventoryRowAdapter.RowViewHolder holder = attachedHolder();
        InventoryItem caps = item("caps", 30);
        holder.bind(caps);
        MeterProbe.advance(40);

        adapter.onViewRecycled(holder);
        assertEquals("nothing keeps running on a pooled row", 0, MeterProbe.shown(bar(holder)));
        MeterProbe.settle();
        assertEquals(0, MeterProbe.shown(bar(holder)));

        holder.bind(caps);
        assertEquals(0, MeterProbe.shown(bar(holder)));
        MeterProbe.settle();
        assertEquals(StockLevel.fillPercent(caps) * PERCENT_TO_SHOWN, MeterProbe.shown(bar(holder)));
    }

    @Test
    public void animationsOffShowTheEndStateAtOnce() {
        AnimatorScale.set(activity, 0f);
        InventoryRowAdapter.RowViewHolder holder = attachedHolder();
        InventoryItem caps = item("caps", 30);

        holder.bind(caps);

        assertEquals(StockLevel.fillPercent(caps) * PERCENT_TO_SHOWN, MeterProbe.shown(bar(holder)));
    }
}
