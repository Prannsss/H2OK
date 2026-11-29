package com.h2ok.prannsss.app.ui.owner.catalog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.Recipe;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.Map;

public class RecipeEditorViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeCatalogRepository catalogRepository;
    private FakeInventoryRepository inventoryRepository;
    private FakeNetworkStatus network;

    @Before
    public void setUp() {
        catalogRepository = new FakeCatalogRepository();
        catalogRepository.ensureSeeded(result -> { });
        inventoryRepository = new FakeInventoryRepository();
        inventoryRepository.seedItems();
        network = new FakeNetworkStatus();
    }

    private RecipeEditorViewModel priceEditor(String sizeId, String typeId) {
        return new RecipeEditorViewModel(new SavedStateHandle(Map.of(
                RecipeEditorViewModel.ARG_KIND, RecipeTargetKind.PRICE.name(),
                RecipeEditorViewModel.ARG_PRIMARY_ID, sizeId,
                RecipeEditorViewModel.ARG_SECONDARY_ID, typeId)),
                catalogRepository, inventoryRepository, network);
    }

    private RecipeEditorViewModel addonEditor(String addonId) {
        return new RecipeEditorViewModel(new SavedStateHandle(Map.of(
                RecipeEditorViewModel.ARG_KIND, RecipeTargetKind.ADDON.name(),
                RecipeEditorViewModel.ARG_PRIMARY_ID, addonId)),
                catalogRepository, inventoryRepository, network);
    }

    private Recipe savedPriceRecipe(String sizeId, String typeId) {
        return catalogRepository.observeCatalog().getValue().getValue()
                .findPrice(sizeId, typeId).get().getRecipe();
    }

    @Test
    public void loadsItemsAndTheSavedRecipe() {
        RecipeEditorViewModel vm = priceEditor("round5", "purified");

        UiState<RecipeEditorData> state = vm.getData().getValue();
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        assertEquals("Round 5-gal · Purified", state.getData().getTargetName());
        assertEquals(7, state.getData().getItems().size());
        assertEquals(Quantity.ofUnits(1), state.getData().getRecipe().quantityOf("caps"));
        assertFalse(vm.getForm().getValue().canSave());
    }

    @Test
    public void editingWithPiecesAndLitersSavesTheRecipe() {
        RecipeEditorViewModel vm = priceEditor("round5", "purified");

        vm.setQuantity("caps", "2");
        vm.setQuantity("water_purified", "19.5");
        vm.setQuantity("seals", "");
        assertTrue(vm.getForm().getValue().canSave());
        vm.save();

        Recipe saved = savedPriceRecipe("round5", "purified");
        assertEquals(Quantity.ofUnits(2), saved.quantityOf("caps"));
        assertEquals(Quantity.ofMilli(19_500L), saved.quantityOf("water_purified"));
        assertEquals(Quantity.ZERO, saved.quantityOf("seals"));
        assertEquals(CatalogMessage.SAVED, vm.getMessages().getValue().peek());
        assertFalse("clean again after saving", vm.getForm().getValue().canSave());
    }

    @Test
    public void anInvalidLiterTextBlocksSaving() {
        RecipeEditorViewModel vm = priceEditor("round5", "purified");

        vm.setQuantity("water_purified", "1.2345");

        assertTrue(vm.getForm().getValue().isInvalid("water_purified"));
        assertFalse(vm.getForm().getValue().canSave());
        vm.save();
        assertEquals(Quantity.ofMilli(18_900L),
                savedPriceRecipe("round5", "purified").quantityOf("water_purified"));

        vm.setQuantity("water_purified", "18.9");
        assertFalse(vm.getForm().getValue().isInvalid("water_purified"));
        assertFalse("back to the saved value", vm.getForm().getValue().isDirty());
    }

    @Test
    public void savesTheRecipeOfAnAddon() {
        RecipeEditorViewModel vm = addonEditor("cap");

        assertEquals("Cap", vm.getData().getValue().getData().getTargetName());
        vm.setQuantity("seals", "1");
        vm.save();

        Recipe saved = catalogRepository.observeCatalog().getValue().getValue()
                .findAddon("cap").get().getRecipe();
        assertEquals(Quantity.ofUnits(1), saved.quantityOf("caps"));
        assertEquals(Quantity.ofUnits(1), saved.quantityOf("seals"));
    }

    @Test
    public void aRecipeForANotOfferedPairCreatesAnInactivePrice() {
        RecipeEditorViewModel vm = priceEditor("jug10", "mineral");
        assertTrue(vm.getData().getValue().getData().getRecipe().isEmpty());

        vm.setQuantity("water_mineral", "10");
        vm.save();

        var created = catalogRepository.observeCatalog().getValue().getValue().allPrices().stream()
                .filter(p -> p.getId().equals("jug10_mineral")).findFirst();
        assertTrue(created.isPresent());
        assertFalse(created.get().isActive());
        assertEquals(Quantity.ofUnits(10), created.get().getRecipe().quantityOf("water_mineral"));
    }

    @Test
    public void offlineBlocksSaving() {
        RecipeEditorViewModel vm = priceEditor("round5", "purified");
        vm.setQuantity("caps", "3");
        network.setOnline(false);

        vm.save();

        assertEquals(CatalogMessage.ERROR_NEEDS_INTERNET, vm.getMessages().getValue().peek());
        assertEquals(Quantity.ofUnits(1), savedPriceRecipe("round5", "purified").quantityOf("caps"));
        assertTrue("the form keeps the edit", vm.getForm().getValue().canSave());
    }

    @Test
    public void aFailedSaveKeepsTheEdit() {
        RecipeEditorViewModel vm = priceEditor("round5", "purified");
        vm.setQuantity("caps", "3");
        catalogRepository.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));

        vm.save();

        assertEquals(CatalogMessage.ERROR_GENERIC, vm.getMessages().getValue().peek());
        assertTrue(vm.getForm().getValue().canSave());
    }

    @Test
    public void anUnknownTargetShowsAnError() {
        RecipeEditorViewModel vm = addonEditor("missing");

        assertEquals(UiState.Status.ERROR, vm.getData().getValue().getStatus());
        assertNotNull(vm.getData().getValue().getError());
    }

    @Test
    public void currentQuantityReflectsTheDraft() {
        RecipeEditorViewModel vm = priceEditor("round5", "purified");

        vm.setQuantity("filters", "4");

        assertEquals(Quantity.ofUnits(4), vm.currentQuantity("filters"));
        assertEquals(Quantity.ofUnits(1), vm.currentQuantity(CatalogSeedData.ITEM_CAPS));
    }
}
