package com.h2ok.prannsss.app.ui.motion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.R;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ListEntranceTest {

    private static final int ROWS = 12;

    private Activity activity;

    @After
    public void restoreScale() {
        AnimatorScale.reset();
    }

    private static final class RowAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private int count;

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            TextView row = new TextView(parent.getContext());
            row.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 40));
            return new RecyclerView.ViewHolder(row) { };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            ((TextView) holder.itemView).setText("row " + position);
        }

        @Override
        public int getItemCount() {
            return count;
        }
    }

    private RecyclerView list(RowAdapter adapter) {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        AnimatorScale.set(activity, 1f);
        ContextThemeWrapper themed = new ContextThemeWrapper(activity, R.style.Theme_H2OK);
        RecyclerView list = new RecyclerView(themed);
        list.setLayoutManager(new LinearLayoutManager(themed));
        list.setAdapter(adapter);
        FrameLayout root = new FrameLayout(themed);
        root.addView(list, new FrameLayout.LayoutParams(400, 600));
        activity.setContentView(root);
        Robolectric.flushForegroundThreadScheduler();
        return list;
    }

    private static void frame() {
        ShadowLooper.idleMainLooper(16, TimeUnit.MILLISECONDS);
    }

    private static void load(RecyclerView list, RowAdapter adapter, int rows) {
        adapter.count = rows;
        adapter.notifyDataSetChanged();
        list.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, 400, 600);
    }

    @Test
    public void riseAndFadeThenEverythingEndsAtRest() {
        RowAdapter adapter = new RowAdapter();
        RecyclerView list = list(adapter);
        ListEntrance entrance = new ListEntrance();
        entrance.play(list);
        load(list, adapter, ROWS);
        list.getViewTreeObserver().dispatchOnPreDraw();
        assertTrue(list.getChildCount() > 0);
        assertEquals("rows wait invisible for their turn", 0f, list.getChildAt(0).getAlpha(),
                0.001f);
        for (int i = 0; i < 60; i++) {
            frame();
        }
        for (int i = 0; i < list.getChildCount(); i++) {
            assertEquals(1f, list.getChildAt(i).getAlpha(), 0.001f);
            assertEquals(0f, list.getChildAt(i).getTranslationY(), 0.001f);
        }
    }

    @Test
    public void staggerDelayIsCapped() {
        RowAdapter adapter = new RowAdapter();
        RecyclerView list = list(adapter);
        ListEntrance entrance = new ListEntrance();
        entrance.play(list);
        load(list, adapter, ROWS);
        list.getViewTreeObserver().dispatchOnPreDraw();
        int cap = list.getResources().getInteger(R.integer.motion_list_stagger_cap);
        long step = list.getResources().getInteger(R.integer.motion_list_stagger_step);
        assertTrue(list.getChildCount() > cap + 1);
        assertEquals(cap * step, list.getChildAt(cap).animate().getStartDelay());
        assertEquals("beyond the cap rows start together", cap * step,
                list.getChildAt(cap + 1).animate().getStartDelay());
    }

    @Test
    public void playsOnlyOnce() {
        RowAdapter adapter = new RowAdapter();
        RecyclerView list = list(adapter);
        ListEntrance entrance = new ListEntrance();
        entrance.play(list);
        load(list, adapter, ROWS);
        list.getViewTreeObserver().dispatchOnPreDraw();
        for (int i = 0; i < 60; i++) {
            frame();
        }
        entrance.play(list);
        load(list, adapter, ROWS + 1);
        list.getViewTreeObserver().dispatchOnPreDraw();
        assertEquals(1f, list.getChildAt(0).getAlpha(), 0.001f);
    }

    @Test
    public void animationsOffLeavesRowsAtRest() {
        RowAdapter adapter = new RowAdapter();
        RecyclerView list = list(adapter);
        AnimatorScale.set(activity, 0f);
        ListEntrance entrance = new ListEntrance();
        entrance.play(list);
        load(list, adapter, ROWS);
        list.getViewTreeObserver().dispatchOnPreDraw();
        for (int i = 0; i < list.getChildCount(); i++) {
            assertEquals(1f, list.getChildAt(i).getAlpha(), 0.001f);
            assertEquals(0f, list.getChildAt(i).getTranslationY(), 0.001f);
        }
        ListEntrance.applyItemAnimator(list);
        assertNull(list.getItemAnimator());
    }

    @Test
    public void cancelPutsRowsBackAtRest() {
        RowAdapter adapter = new RowAdapter();
        RecyclerView list = list(adapter);
        ListEntrance entrance = new ListEntrance();
        entrance.play(list);
        load(list, adapter, ROWS);
        list.getViewTreeObserver().dispatchOnPreDraw();
        entrance.cancel();
        for (int i = 0; i < list.getChildCount(); i++) {
            assertEquals(1f, list.getChildAt(i).getAlpha(), 0.001f);
        }
    }

    @Test
    public void itemAnimatorIsSetWhenAnimationsAreOn() {
        RowAdapter adapter = new RowAdapter();
        RecyclerView list = list(adapter);
        ListEntrance.applyItemAnimator(list);
        assertNotNull(list.getItemAnimator());
        Context unused = list.getContext();
        assertNotNull(unused);
    }
}
