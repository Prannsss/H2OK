package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.os.Looper;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.databinding.FragmentCatalogBinding;
import com.h2ok.prannsss.app.databinding.FragmentCatalogRecipeEditorBinding;
import com.h2ok.prannsss.app.databinding.SheetCatalogAddonBinding;
import com.h2ok.prannsss.app.databinding.SheetCatalogPriceBinding;
import com.h2ok.prannsss.app.databinding.SheetCatalogSizeBinding;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.ui.owner.catalog.CatalogScreen;
import com.h2ok.prannsss.app.ui.owner.catalog.CatalogTab;
import com.h2ok.prannsss.app.ui.owner.catalog.CatalogViewModel;
import com.h2ok.prannsss.app.ui.owner.catalog.FeesViewModel;
import com.h2ok.prannsss.app.ui.owner.catalog.RecipeEditorScreen;
import com.h2ok.prannsss.app.ui.owner.catalog.RecipeEditorViewModel;
import com.h2ok.prannsss.app.ui.owner.catalog.RecipeTargetKind;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.util.Map;

/** Stage 2 previews of the Catalog &amp; prices screen, its edit sheets and the recipe editor. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class CatalogPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final int SCREEN_HEIGHT_PX = 2400;
    private static final int LAYOUT_PASSES = 3;

    @Test
    public void containersLight() throws Exception {
        renderTab("", CatalogTab.CONTAINERS, "catalog_containers_light");
    }

    @Test
    public void containersDark() throws Exception {
        renderTab("+night", CatalogTab.CONTAINERS, "catalog_containers_dark");
    }

    @Test
    public void waterLight() throws Exception {
        renderTab("", CatalogTab.WATER, "catalog_water_light");
    }

    @Test
    public void waterDark() throws Exception {
        renderTab("+night", CatalogTab.WATER, "catalog_water_dark");
    }

    @Test
    public void pricesLight() throws Exception {
        renderTab("", CatalogTab.PRICES, "catalog_prices_light");
    }

    @Test
    public void pricesDark() throws Exception {
        renderTab("+night", CatalogTab.PRICES, "catalog_prices_dark");
    }

    @Test
    public void addonsLight() throws Exception {
        renderTab("", CatalogTab.ADDONS, "catalog_addons_light");
    }

    @Test
    public void addonsDark() throws Exception {
        renderTab("+night", CatalogTab.ADDONS, "catalog_addons_dark");
    }

    @Test
    public void feesLight() throws Exception {
        renderTab("", CatalogTab.FEES, "catalog_fees_light");
    }

    @Test
    public void feesDark() throws Exception {
        renderTab("+night", CatalogTab.FEES, "catalog_fees_dark");
    }

    @Test
    public void sizeSheetLight() throws Exception {
        renderSizeSheet("", "catalog_size_sheet_light", false);
    }

    @Test
    public void sizeSheetDark() throws Exception {
        renderSizeSheet("+night", "catalog_size_sheet_dark", false);
    }

    @Test
    public void sizeSheetWithErrorLight() throws Exception {
        renderSizeSheet("", "catalog_size_sheet_error_light", true);
    }

    @Test
    public void addonSheetLight() throws Exception {
        renderAddonSheet("", "catalog_addon_sheet_light");
    }

    @Test
    public void priceSheetLight() throws Exception {
        renderPriceSheet("", "catalog_price_sheet_light");
    }

    @Test
    public void priceSheetDark() throws Exception {
        renderPriceSheet("+night", "catalog_price_sheet_dark");
    }

    @Test
    public void recipeEditorLight() throws Exception {
        renderRecipeEditor("", "catalog_recipe_editor_light");
    }

    @Test
    public void recipeEditorDark() throws Exception {
        renderRecipeEditor("+night", "catalog_recipe_editor_dark");
    }

    @Test
    public void pricesFourTypesLight() throws Exception {
        renderTab("", CatalogTab.PRICES, "catalog_prices_4types_light", true);
    }

    @Test
    public void pricesFourTypesDark() throws Exception {
        renderTab("+night", CatalogTab.PRICES, "catalog_prices_4types_dark", true);
    }

    private void renderTab(String qualifiers, CatalogTab tab, String name) throws Exception {
        renderTab(qualifiers, tab, name, false);
    }

    private void renderTab(String qualifiers, CatalogTab tab, String name, boolean extraType)
            throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeCatalogRepository catalogRepository = new FakeCatalogRepository();
        FakeNetworkStatus network = new FakeNetworkStatus();
        FakeStationRepository stationRepository = new FakeStationRepository();
        stationRepository.setSettings(StationSettings.defaults());
        CatalogViewModel viewModel = new CatalogViewModel(catalogRepository, network);
        // Show a hidden size and water type so the dimmed state is visible.
        viewModel.setSizeActive("jug10", false);
        viewModel.setWaterTypeActive("alkaline", false);
        if (extraType) {
            viewModel.saveWaterType(null, "Distilled");
        }
        FeesViewModel feesViewModel = new FeesViewModel(stationRepository, network);
        FragmentCatalogBinding binding = FragmentCatalogBinding.inflate(LayoutInflater.from(context));
        CatalogScreen.bind(binding, viewModel, feesViewModel, startedOwner(), new IdleHost());
        View root = binding.getRoot();
        show(context, root);
        layout(root, width(context));
        binding.catalogPager.setCurrentItem(tab.ordinal(), false);
        layout(root, width(context));
        // The extended button animates its width; settle it for the still image.
        binding.catalogFab.extend();
        binding.catalogFab.getLayoutParams().width = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
        binding.catalogFab.requestLayout();
        layout(root, width(context));
        File out = PreviewRenderer.render(root, width(context), SCREEN_HEIGHT_PX, surface(context), name);
        assertTrue(out.exists());
    }

    private void renderSizeSheet(String qualifiers, String name, boolean withError) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetCatalogSizeBinding binding = SheetCatalogSizeBinding.inflate(LayoutInflater.from(context));
        binding.catalogSizeTitle.setText(R.string.catalog_sheet_size_edit);
        binding.catalogSizeNameInput.setText("Round 5-gallon");
        binding.catalogSizeShortNameInput.setText("Round 5-gal");
        if (withError) {
            binding.catalogSizeLitersInput.setText("1.2345");
            binding.catalogSizeLitersLayout.setError(context.getString(R.string.catalog_error_decimals));
            binding.catalogSizeSave.setEnabled(false);
        } else {
            binding.catalogSizeLitersInput.setText("18.9");
        }
        show(context, binding.getRoot());
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(context),
                sheetSurface(context), name);
        assertTrue(out.exists());
    }

    private void renderAddonSheet(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetCatalogAddonBinding binding = SheetCatalogAddonBinding.inflate(LayoutInflater.from(context));
        binding.catalogAddonTitle.setText(R.string.catalog_sheet_addon_edit);
        binding.catalogAddonNameInput.setText("New 5-gal container");
        binding.catalogAddonPriceLayout.getEditText().setText("200");
        binding.catalogAddonRecipeSummary.setText(context.getResources().getQuantityString(
                R.plurals.catalog_recipe_row_count, 1, 1));
        show(context, binding.getRoot());
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(context),
                sheetSurface(context), name);
        assertTrue(out.exists());
    }

    private void renderPriceSheet(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetCatalogPriceBinding binding = SheetCatalogPriceBinding.inflate(LayoutInflater.from(context));
        binding.catalogPriceTitle.setText(context.getString(R.string.catalog_sheet_price_title,
                "Round 5-gal", "Purified"));
        binding.catalogPriceOfferedSwitch.setChecked(true);
        binding.catalogPricePriceLayout.getEditText().setText("30");
        binding.catalogPriceRecipeSummary.setText(context.getResources().getQuantityString(
                R.plurals.catalog_recipe_row_count, 3, 3));
        show(context, binding.getRoot());
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(context),
                sheetSurface(context), name);
        assertTrue(out.exists());
    }

    private void renderRecipeEditor(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeCatalogRepository catalogRepository = new FakeCatalogRepository();
        catalogRepository.ensureSeeded(result -> { });
        FakeInventoryRepository inventoryRepository = new FakeInventoryRepository();
        inventoryRepository.seedItems();
        RecipeEditorViewModel viewModel = new RecipeEditorViewModel(new SavedStateHandle(Map.of(
                RecipeEditorViewModel.ARG_KIND, RecipeTargetKind.PRICE.name(),
                RecipeEditorViewModel.ARG_PRIMARY_ID, "round5",
                RecipeEditorViewModel.ARG_SECONDARY_ID, "purified")),
                catalogRepository, inventoryRepository, new FakeNetworkStatus());
        FragmentCatalogRecipeEditorBinding binding = FragmentCatalogRecipeEditorBinding.inflate(
                LayoutInflater.from(context));
        RecipeEditorScreen.bind(binding, viewModel, startedOwner(), new RecipeIdleHost());
        View root = binding.getRoot();
        show(context, root);
        layout(root, width(context));
        File out = PreviewRenderer.render(root, width(context), SCREEN_HEIGHT_PX, surface(context), name);
        assertTrue(out.exists());
    }

    private static void layout(View root, int widthPx) {
        for (int i = 0; i < LAYOUT_PASSES; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(SCREEN_HEIGHT_PX, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        }
    }

    private static void applyQualifiers(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
    }

    /** An activity whose window shows the view, so icons, hints and progress draw as on a device. */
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
        return resolveColor(context, com.google.android.material.R.attr.colorSurface);
    }

    private static int sheetSurface(Context context) {
        return resolveColor(context, com.google.android.material.R.attr.colorSurfaceContainerLow);
    }

    private static int resolveColor(Context context, int attr) {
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

    /** A host for the catalog screen that is only rendered, never interacted with. */
    private static final class IdleHost implements CatalogScreen.Host {
        @Override
        public void showMessage(@StringRes int messageRes) {
        }

        @Override
        public void editSize(@Nullable String sizeId) {
        }

        @Override
        public void editWaterType(@Nullable String typeId) {
        }

        @Override
        public void editAddon(@Nullable String addonId) {
        }

        @Override
        public void editPrice(@NonNull String sizeId, @NonNull String typeId) {
        }
    }

    /** A host for the recipe editor that is only rendered. */
    private static final class RecipeIdleHost implements RecipeEditorScreen.Host {
        @Override
        public void showMessage(@StringRes int messageRes) {
        }

        @Override
        public void closeSaved() {
        }
    }
}
