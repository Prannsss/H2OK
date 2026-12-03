package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.os.Looper;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;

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
import com.h2ok.prannsss.app.databinding.FragmentInventoryListBinding;
import com.h2ok.prannsss.app.databinding.SheetInventoryAdjustBinding;
import com.h2ok.prannsss.app.databinding.SheetInventoryItemBinding;
import com.h2ok.prannsss.app.databinding.SheetInventoryStockInBinding;
import com.h2ok.prannsss.app.domain.model.AdjustReason;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.ui.owner.inventory.InventoryItemScreen;
import com.h2ok.prannsss.app.ui.owner.inventory.InventoryItemViewModel;
import com.h2ok.prannsss.app.ui.owner.inventory.InventoryListScreen;
import com.h2ok.prannsss.app.ui.owner.inventory.InventoryListViewModel;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

/** Stage 2 previews of the owner inventory screens and sheets, light and dark. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class InventoryPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final Instant NOW = Instant.parse("2026-11-29T09:41:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    public void listLight() throws Exception {
        renderList("", "inventory_list_light");
    }

    @Test
    public void listDark() throws Exception {
        renderList("+night", "inventory_list_dark");
    }

    @Test
    public void itemLight() throws Exception {
        renderItem("", "inventory_item_light");
    }

    @Test
    public void itemDark() throws Exception {
        renderItem("+night", "inventory_item_dark");
    }

    @Test
    public void stockInSheetLight() throws Exception {
        renderStockIn("", "inventory_stock_in_sheet_light");
    }

    @Test
    public void stockInSheetDark() throws Exception {
        renderStockIn("+night", "inventory_stock_in_sheet_dark");
    }

    @Test
    public void adjustSheetLight() throws Exception {
        renderAdjust("", "inventory_adjust_sheet_light");
    }

    @Test
    public void adjustSheetDark() throws Exception {
        renderAdjust("+night", "inventory_adjust_sheet_dark");
    }

    @Test
    public void addItemSheetLight() throws Exception {
        renderAddItem("", "inventory_add_item_sheet_light");
    }

    @Test
    public void addItemSheetDark() throws Exception {
        renderAddItem("+night", "inventory_add_item_sheet_dark");
    }

    private void renderList(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeInventoryRepository inventory = seededInventory();
        InventoryListViewModel viewModel = new InventoryListViewModel(inventory,
                new FakeCatalogRepository(), CLOCK, new FakeNetworkStatus());
        FragmentInventoryListBinding binding = FragmentInventoryListBinding.inflate(
                LayoutInflater.from(context));
        InventoryListScreen.bind(binding, viewModel, startedOwner(), new IdleListHost());
        show(context, binding.getRoot());
        save(binding.getRoot(), context, surface(context), name);
    }

    private void renderItem(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeInventoryRepository inventory = seededInventory();
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        InventoryItemViewModel viewModel = new InventoryItemViewModel(
                new SavedStateHandle(Map.of(InventoryItemViewModel.ARG_ITEM_ID, "caps")),
                inventory, catalog, CLOCK, new FakeNetworkStatus());
        FragmentInventoryItemBinding binding = FragmentInventoryItemBinding.inflate(
                LayoutInflater.from(context));
        InventoryItemScreen.bind(binding, viewModel, startedOwner(), new IdleItemHost());
        show(context, binding.getRoot());
        save(binding.getRoot(), context, surface(context), name);
    }

    private void renderStockIn(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetInventoryStockInBinding binding = SheetInventoryStockInBinding.inflate(
                LayoutInflater.from(context));
        binding.inventoryStockInQtyLayout.setHint(
                context.getString(R.string.inventory_stock_in_quantity_label, "pcs"));
        binding.inventoryStockInQtyInput.setText("100");
        binding.inventoryStockInDateInput.setText(
                context.getString(R.string.inventory_stock_in_date_today, "Nov 29, 2026"));
        binding.inventoryStockInCostLayout.getEditText().setText("1,250.50");
        binding.inventoryStockInNoteInput.setText("Delivery from the supplier");
        show(context, binding.getRoot());
        save(binding.getRoot(), context, sheetSurface(context), name);
    }

    private void renderAdjust(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetInventoryAdjustBinding binding = SheetInventoryAdjustBinding.inflate(
                LayoutInflater.from(context));
        binding.inventoryAdjustQtyLayout.setHint(
                context.getString(R.string.inventory_adjust_quantity_label, "pcs"));
        binding.inventoryAdjustDirection.check(R.id.inventoryAdjustRemove);
        binding.inventoryAdjustQtyInput.setText("120");
        binding.inventoryAdjustWarning.setVisibility(View.VISIBLE);
        binding.inventoryAdjustWarningText.setText(context.getString(
                R.string.inventory_adjust_below_zero, "−23 pcs"));
        binding.inventoryAdjustReasons.check(R.id.inventoryReasonOther);
        binding.inventoryAdjustNoteLayout.setHint(
                context.getString(R.string.inventory_adjust_note_required_label));
        binding.inventoryAdjustNoteInput.setText("Box of caps fell in the water");
        show(context, binding.getRoot());
        save(binding.getRoot(), context, sheetSurface(context), name);
    }

    private void renderAddItem(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetInventoryItemBinding binding = SheetInventoryItemBinding.inflate(
                LayoutInflater.from(context));
        binding.inventoryItemNameInput.setText("Spare filters");
        binding.inventoryItemReorderInput.setText("2");
        show(context, binding.getRoot());
        save(binding.getRoot(), context, sheetSurface(context), name);
    }

    private static void save(View root, Context context, int background, String name)
            throws Exception {
        File out = PreviewRenderer.renderFullHeight(root, width(context), background, name);
        assertTrue(out.exists());
    }

    /** Items for the previews: one low item (Seals), caps with a few movements. */
    private static FakeInventoryRepository seededInventory() {
        FakeInventoryRepository inventory = new FakeInventoryRepository();
        inventory.putItem(item("water_purified", "Purified water", QuantityUnit.LITERS,
                "2430", "1000", NOW.minusSeconds(5L * 86_400)));
        inventory.putItem(item("water_mineral", "Mineral water", QuantityUnit.LITERS,
                "1250.5", "500", NOW.minusSeconds(9L * 86_400)));
        inventory.putItem(item("seals", "Seals", QuantityUnit.PIECES, "12", "50",
                NOW.minusSeconds(14L * 86_400)));
        inventory.putItem(item("filters", "Filters", QuantityUnit.PIECES, "6", "2", null));
        inventory.putItem(item("caps", "Caps", QuantityUnit.PIECES, "0", "50", null));
        inventory.record(StockMovement.stockIn("caps", Quantity.ofUnits(100), 125_050L,
                Instant.parse("2026-11-26T14:05:00Z"), "Supplier delivery"), r -> { });
        inventory.record(StockMovement.adjust("caps", Quantity.ofUnits(-3), AdjustReason.DAMAGED,
                "Cracked in storage", Instant.parse("2026-11-27T15:15:00Z")), r -> { });
        inventory.record(StockMovement.adjust("caps", Quantity.ofUnits(5),
                AdjustReason.COUNT_CORRECTION, "", Instant.parse("2026-11-28T08:30:00Z")),
                r -> { });
        inventory.record(StockMovement.adjust("caps", Quantity.ofUnits(-5), AdjustReason.OTHER,
                "Given to a neighbour", Instant.parse("2026-11-29T07:10:00Z")), r -> { });
        return inventory;
    }

    private static InventoryItem item(String id, String name, QuantityUnit unit, String onHand,
            String reorder, Instant lastIn) {
        return InventoryItem.of(id, name, unit, Quantity.parse(onHand), Quantity.parse(reorder),
                lastIn);
    }

    private static void applyQualifiers(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
    }

    private static Context themed() {
        return new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.Theme_H2OK);
    }

    /** An activity whose window shows the view, so progress indicators draw. */
    private static Activity attached() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        return activity;
    }

    private static void show(Activity activity, View root) {
        activity.setContentView(root);
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2));
    }

    private static int width(Context context) {
        return context.getResources().getDisplayMetrics().widthPixels;
    }

    private static int surface(Context context) {
        return resolve(context, com.google.android.material.R.attr.colorSurface);
    }

    private static int sheetSurface(Context context) {
        return resolve(context, com.google.android.material.R.attr.colorSurfaceContainerLow);
    }

    private static int resolve(Context context, int attr) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attr, value, true);
        return value.data;
    }

    private static LifecycleOwner startedOwner() {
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

    /** A host for screens that are only rendered, never interacted with. */
    private static final class IdleListHost implements InventoryListScreen.Host {
        @Override
        public void showMessage(@StringRes int messageRes) {
        }

        @Override
        public void openItem(@NonNull InventoryItem item) {
        }

        @Override
        public void openAddItem() {
        }
    }

    /** A host for screens that are only rendered, never interacted with. */
    private static final class IdleItemHost implements InventoryItemScreen.Host {
        @Override
        public void showMessage(@StringRes int messageRes) {
        }

        @Override
        public void openStockIn() {
        }

        @Override
        public void openAdjust() {
        }
    }
}
