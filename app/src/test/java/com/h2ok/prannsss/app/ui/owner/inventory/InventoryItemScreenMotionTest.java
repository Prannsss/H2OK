package com.h2ok.prannsss.app.ui.owner.inventory;

import static org.junit.Assert.assertEquals;

import android.app.Activity;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.databinding.FragmentInventoryItemBinding;
import com.h2ok.prannsss.app.domain.StockLevel;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.ui.motion.AnimatorScale;
import com.h2ok.prannsss.app.ui.motion.MeterProbe;
import com.h2ok.prannsss.app.ui.owner.dashboard.DashboardFixtures;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class InventoryItemScreenMotionTest {

    private static final Clock CLOCK = Clock.fixed(DashboardFixtures.NOW, ZoneOffset.UTC);
    private static final int PERCENT_TO_SHOWN = 100;

    private FragmentInventoryItemBinding binding;
    private FakeInventoryRepository inventory;

    @After
    public void restoreScale() {
        AnimatorScale.reset();
    }

    private void open(float scale, InventoryItem item) {
        inventory = new FakeInventoryRepository();
        inventory.putItem(item);
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        InventoryItemViewModel viewModel = new InventoryItemViewModel(
                new SavedStateHandle(Map.of(InventoryItemViewModel.ARG_ITEM_ID, item.getId())),
                inventory, catalog, CLOCK, new FakeNetworkStatus());
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        AnimatorScale.set(activity, scale);
        binding = FragmentInventoryItemBinding.inflate(LayoutInflater.from(activity));
        activity.setContentView(binding.getRoot());
        InventoryItemScreen.bind(binding, viewModel, started(), new InventoryItemScreen.Host() {
            @Override
            public void showMessage(@StringRes int messageRes) {
            }

            @Override
            public void openStockIn() {
            }

            @Override
            public void openAdjust() {
            }
        });
    }

    private static LifecycleOwner started() {
        return new LifecycleOwner() {
            private final LifecycleRegistry registry = new LifecycleRegistry(this);

            {
                registry.setCurrentState(Lifecycle.State.RESUMED);
            }

            @NonNull
            @Override
            public Lifecycle getLifecycle() {
                return registry;
            }
        };
    }

    @Test
    public void theLevelBarFillsFromFlatThenGlidesWhenStockChanges() {
        InventoryItem caps = DashboardFixtures.item("caps", "Caps", 30, 20);
        open(1f, caps);
        int first = StockLevel.fillPercent(caps) * PERCENT_TO_SHOWN;

        assertEquals("starts flat", 0, MeterProbe.shown(binding.inventoryItemBar));
        MeterProbe.settle();
        assertEquals(first, MeterProbe.shown(binding.inventoryItemBar));

        InventoryItem restocked = DashboardFixtures.item("caps", "Caps", 60, 20);
        inventory.putItem(restocked);
        assertEquals("glides from where it was", first, MeterProbe.shown(binding.inventoryItemBar));
        MeterProbe.settle();
        assertEquals(StockLevel.fillPercent(restocked) * PERCENT_TO_SHOWN,
                MeterProbe.shown(binding.inventoryItemBar));
    }

    @Test
    public void animationsOffShowTheLevelAtOnce() {
        InventoryItem caps = DashboardFixtures.item("caps", "Caps", 30, 20);
        open(0f, caps);

        assertEquals(StockLevel.fillPercent(caps) * PERCENT_TO_SHOWN,
                MeterProbe.shown(binding.inventoryItemBar));
    }
}
