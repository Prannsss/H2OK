package com.h2ok.prannsss.app.ui.motion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import android.app.Activity;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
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

/** The per-screen list motion: entrance once, add/remove animator only after the first rows. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ListMotionTest {

    private static final int ROWS = 8;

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

    private static final class Owner implements LifecycleOwner {
        private final LifecycleRegistry registry = LifecycleRegistry.createUnsafe(this);

        Owner() {
            registry.setCurrentState(Lifecycle.State.RESUMED);
        }

        @NonNull
        @Override
        public Lifecycle getLifecycle() {
            return registry;
        }
    }

    private RecyclerView list(RowAdapter adapter, float animatorScale) {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        AnimatorScale.set(activity, animatorScale);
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

    private static void load(RecyclerView list, RowAdapter adapter, int rows) {
        adapter.count = rows;
        adapter.notifyDataSetChanged();
        list.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, 400, 600);
        list.getViewTreeObserver().dispatchOnPreDraw();
    }

    private static void frames(int count) {
        for (int i = 0; i < count; i++) {
            ShadowLooper.idleMainLooper(16, TimeUnit.MILLISECONDS);
        }
    }

    @Test
    public void entrancePlaysOnTheFirstRowsOnly() {
        RowAdapter adapter = new RowAdapter();
        RecyclerView list = list(adapter, 1f);
        ListMotion motion = ListMotion.attach(list, new Owner());
        motion.onSubmitted();
        load(list, adapter, ROWS);
        assertEquals("first rows wait invisible for their turn", 0f,
                list.getChildAt(0).getAlpha(), 0.001f);
        frames(60);
        assertEquals(1f, list.getChildAt(0).getAlpha(), 0.001f);

        motion.onSubmitted();
        load(list, adapter, ROWS + 1);
        assertEquals("a refresh never replays the entrance", 1f,
                list.getChildAt(0).getAlpha(), 0.001f);
    }

    @Test
    public void addRemoveAnimatorWaitsForTheFirstRows() {
        RowAdapter adapter = new RowAdapter();
        RecyclerView list = list(adapter, 1f);
        ListMotion motion = ListMotion.attach(list, new Owner());
        assertNull(list.getItemAnimator());
        motion.onSubmitted();
        list.getViewTreeObserver().dispatchOnPreDraw();
        assertNull("no rows yet", list.getItemAnimator());
        load(list, adapter, ROWS);
        assertNotNull(list.getItemAnimator());
    }

    @Test
    public void destroyingTheViewLifecycleStopsTheEntrance() {
        RowAdapter adapter = new RowAdapter();
        RecyclerView list = list(adapter, 1f);
        Owner owner = new Owner();
        ListMotion motion = ListMotion.attach(list, owner);
        motion.onSubmitted();
        load(list, adapter, ROWS);
        owner.registry.setCurrentState(Lifecycle.State.DESTROYED);
        for (int i = 0; i < list.getChildCount(); i++) {
            assertEquals(1f, list.getChildAt(i).getAlpha(), 0.001f);
            assertEquals(0f, list.getChildAt(i).getTranslationY(), 0.001f);
        }
    }

    @Test
    public void animationsOffShowsRowsAtRestAndNoAnimator() {
        RowAdapter adapter = new RowAdapter();
        RecyclerView list = list(adapter, 0f);
        ListMotion motion = ListMotion.attach(list, new Owner());
        motion.onSubmitted();
        load(list, adapter, ROWS);
        assertEquals(1f, list.getChildAt(0).getAlpha(), 0.001f);
        assertNull(list.getItemAnimator());
    }
}
