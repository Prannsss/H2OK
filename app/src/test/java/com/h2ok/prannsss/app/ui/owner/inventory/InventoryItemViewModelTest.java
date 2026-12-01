package com.h2ok.prannsss.app.ui.owner.inventory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.domain.model.AdjustReason;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

public class InventoryItemViewModelTest {

    private static final Instant NOW = Instant.parse("2026-11-29T09:41:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 29);

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeInventoryRepository inventory;
    private FakeCatalogRepository catalog;
    private FakeNetworkStatus network;

    @Before
    public void setUp() {
        inventory = new FakeInventoryRepository();
        catalog = new FakeCatalogRepository();
        network = new FakeNetworkStatus();
        inventory.seedItems();
        catalog.ensureSeeded(result -> { });
    }

    private InventoryItemViewModel viewModel(String itemId) {
        return new InventoryItemViewModel(new SavedStateHandle(Map.of("itemId", itemId)),
                inventory, catalog, Clock.fixed(NOW, ZoneOffset.UTC), network);
    }

    private static InventoryItem item() {
        return CatalogSeedData.create().getItems().stream()
                .filter(i -> i.getId().equals(CatalogSeedData.ITEM_CAPS)).findFirst().orElseThrow();
    }

    private static InventoryItem liters(long onHandMilli) {
        return InventoryItem.of("water_purified", "Purified water", QuantityUnit.LITERS,
                Quantity.ofMilli(onHandMilli), Quantity.ofUnits(100), null);
    }

    private InventoryItem current(InventoryItemViewModel vm) {
        return vm.getItem().getValue().getData();
    }

    @Test
    public void showsTheItem() {
        InventoryItemViewModel vm = viewModel("caps");

        assertEquals(UiState.Status.SUCCESS, vm.getItem().getValue().getStatus());
        assertEquals("Caps", current(vm).getName());
    }

    @Test
    public void unknownItemIsAnError() {
        InventoryItemViewModel vm = viewModel("nope");

        assertEquals(UiState.Status.ERROR, vm.getItem().getValue().getStatus());
        assertEquals(AppError.Kind.NOT_FOUND, vm.getItem().getValue().getError().getKind());
    }

    @Test
    public void stockInAddsToOnHand() {
        InventoryItemViewModel vm = viewModel("caps");

        FormErrors errors = vm.stockIn("100", TODAY, "", "");

        assertTrue(errors.isEmpty());
        assertEquals(Quantity.ofUnits(100), current(vm).getOnHand());
        assertEquals(NOW, current(vm).getLastStockInAt());
        assertEquals(InventoryMessage.STOCK_UPDATED, vm.getMessages().getValue().consume());
        assertNotNull(vm.getSaved().getValue().consume());
    }

    @Test
    public void stockInRejectsZeroNegativeAndNonsense() {
        InventoryItemViewModel vm = viewModel("caps");

        assertTrue(vm.stockIn("0", TODAY, "", "").has(InventoryInputError.QUANTITY_NOT_POSITIVE));
        assertTrue(vm.stockIn("-5", TODAY, "", "").has(InventoryInputError.QUANTITY_NOT_POSITIVE));
        assertTrue(vm.stockIn("", TODAY, "", "").has(InventoryInputError.QUANTITY_INVALID));
        assertTrue(vm.stockIn("abc", TODAY, "", "").has(InventoryInputError.QUANTITY_INVALID));
        assertTrue(vm.stockIn("2.5", TODAY, "", "").has(InventoryInputError.QUANTITY_INVALID));
        assertEquals(Quantity.ZERO, current(vm).getOnHand());
    }

    @Test
    public void stockInLitersAcceptsDecimals() {
        inventory.putItem(liters(0));
        InventoryItemViewModel vm = viewModel("water_purified");

        assertTrue(vm.stockIn("1,250.5", TODAY, "", "").isEmpty());
        assertEquals(Quantity.parse("1250.5"), current(vm).getOnHand());
        assertTrue(vm.stockIn("1.2345", TODAY, "", "").has(InventoryInputError.QUANTITY_INVALID));
    }

    @Test
    public void stockInRejectsFutureAndMissingDate() {
        InventoryItemViewModel vm = viewModel("caps");

        assertTrue(vm.stockIn("5", TODAY.plusDays(1), "", "")
                .has(InventoryInputError.DATE_IN_FUTURE));
        assertTrue(vm.stockIn("5", null, "", "").has(InventoryInputError.DATE_MISSING));
        assertEquals(Quantity.ZERO, current(vm).getOnHand());
    }

    @Test
    public void stockInRejectsBadCost() {
        InventoryItemViewModel vm = viewModel("caps");

        assertTrue(vm.stockIn("5", TODAY, "abc", "").has(InventoryInputError.COST_INVALID));
        assertTrue(vm.stockIn("5", TODAY, "-10", "").has(InventoryInputError.COST_INVALID));
        assertTrue(vm.stockIn("5", TODAY, "1.234", "").has(InventoryInputError.COST_INVALID));
    }

    @Test
    public void stockInStoresCostInCentavosAndNote() {
        InventoryItemViewModel vm = viewModel("caps");

        assertTrue(vm.stockIn("5", TODAY, "250.50", "  From supplier ").isEmpty());

        StockMovement movement = vm.getHistory().getValue().get(0);
        assertEquals(Long.valueOf(25_050L), movement.getCostCentavos());
        assertEquals("From supplier", movement.getNote());
    }

    @Test
    public void stockInWithoutCostHasNoCost() {
        InventoryItemViewModel vm = viewModel("caps");

        vm.stockIn("5", TODAY, "  ", "");

        assertNull(vm.getHistory().getValue().get(0).getCostCentavos());
    }

    @Test
    public void stockInOnAPastDayIsDatedThatDay() {
        InventoryItemViewModel vm = viewModel("caps");

        vm.stockIn("5", LocalDate.of(2026, 11, 27), "", "");

        assertEquals(Instant.parse("2026-11-27T12:00:00Z"), vm.getHistory().getValue().get(0).getAt());
    }

    @Test
    public void adjustNeedsAReason() {
        InventoryItemViewModel vm = viewModel("caps");

        assertTrue(vm.adjust(false, "3", null, "").has(InventoryInputError.REASON_REQUIRED));
        assertEquals(0, vm.getHistory().getValue().size());
    }

    @Test
    public void validateAdjustChecksWithoutRecording() {
        InventoryItemViewModel vm = viewModel("caps");

        assertTrue(vm.validateAdjust(false, "3", AdjustReason.LOST, "").isEmpty());
        assertEquals("nothing is recorded by a check", 0, vm.getHistory().getValue().size());
        assertTrue(vm.validateAdjust(false, "x", AdjustReason.LOST, "")
                .has(InventoryInputError.QUANTITY_INVALID));
        assertTrue(vm.validateAdjust(false, "3", null, "")
                .has(InventoryInputError.REASON_REQUIRED));
        assertTrue(vm.validateAdjust(false, "3", AdjustReason.OTHER, " ")
                .has(InventoryInputError.NOTE_REQUIRED));
    }

    @Test
    public void adjustOtherNeedsANote() {
        InventoryItemViewModel vm = viewModel("caps");

        assertTrue(vm.adjust(false, "3", AdjustReason.OTHER, "  ")
                .has(InventoryInputError.NOTE_REQUIRED));
        assertTrue(vm.adjust(false, "3", AdjustReason.OTHER, "Spilled").isEmpty());
    }

    @Test
    public void adjustRejectsBadQuantities() {
        InventoryItemViewModel vm = viewModel("caps");

        assertTrue(vm.adjust(true, "0", AdjustReason.LOST, "")
                .has(InventoryInputError.QUANTITY_NOT_POSITIVE));
        assertTrue(vm.adjust(true, "x", AdjustReason.LOST, "")
                .has(InventoryInputError.QUANTITY_INVALID));
    }

    @Test
    public void removeRecordsANegativeQuantity() {
        InventoryItemViewModel vm = viewModel("caps");
        vm.stockIn("10", TODAY, "", "");

        assertTrue(vm.adjust(false, "3", AdjustReason.LOST, "").isEmpty());

        assertEquals(Quantity.ofUnits(7), current(vm).getOnHand());
        StockMovement latest = vm.getHistory().getValue().get(0);
        assertEquals(StockMovementType.ADJUST, latest.getType());
        assertEquals(Quantity.ofUnits(-3), latest.getQty());
        assertEquals(AdjustReason.LOST, latest.getReason());
    }

    @Test
    public void addRecordsAPositiveQuantity() {
        InventoryItemViewModel vm = viewModel("caps");

        assertTrue(vm.adjust(true, "4", AdjustReason.COUNT_CORRECTION, "").isEmpty());

        assertEquals(Quantity.ofUnits(4), current(vm).getOnHand());
    }

    @Test
    public void goingBelowZeroWarnsButIsAllowed() {
        InventoryItemViewModel vm = viewModel("caps");
        vm.stockIn("2", TODAY, "", "");

        assertTrue(vm.wouldGoBelowZero(false, "5"));
        assertEquals(Quantity.ofUnits(-3), vm.belowZeroResult(false, "5"));
        assertFalse(vm.wouldGoBelowZero(false, "2"));
        assertFalse(vm.wouldGoBelowZero(true, "5"));
        assertFalse(vm.wouldGoBelowZero(false, "abc"));
        assertFalse(vm.wouldGoBelowZero(false, "0"));

        assertTrue(vm.adjust(false, "5", AdjustReason.LOST, "").isEmpty());
        assertEquals(Quantity.ofUnits(-3), current(vm).getOnHand());
    }

    @Test
    public void historyIsNewestFirst() {
        InventoryItemViewModel vm = viewModel("caps");
        vm.stockIn("100", LocalDate.of(2026, 11, 25), "", "");
        vm.stockIn("20", LocalDate.of(2026, 11, 27), "", "");
        vm.adjust(false, "3", AdjustReason.DAMAGED, "");

        List<StockMovement> history = vm.getHistory().getValue();

        assertEquals(3, history.size());
        assertEquals(StockMovementType.ADJUST, history.get(0).getType());
        assertEquals(Quantity.ofUnits(20), history.get(1).getQty());
        assertEquals(Quantity.ofUnits(100), history.get(2).getQty());
    }

    @Test
    public void acceptanceStockIn100ThenAdjustMinus3Damaged() {
        InventoryItemViewModel vm = viewModel("caps");

        assertTrue(vm.stockIn("100", TODAY, "", "").isEmpty());
        assertEquals(Quantity.ofUnits(100), current(vm).getOnHand());
        assertTrue(vm.adjust(false, "3", AdjustReason.DAMAGED, "").isEmpty());

        assertEquals(Quantity.ofUnits(97), current(vm).getOnHand());
        List<StockMovement> history = vm.getHistory().getValue();
        assertEquals(2, history.size());
        assertEquals(Quantity.ofUnits(-3), history.get(0).getQty());
        assertEquals(AdjustReason.DAMAGED, history.get(0).getReason());
        assertEquals(Quantity.ofUnits(100), history.get(1).getQty());
    }

    @Test
    public void usedByListsRefillProductsAndAddonsThatUseTheItem() {
        InventoryItemViewModel vm = viewModel("caps");

        List<UsedByLine> lines = vm.getUsedBy().getValue();

        assertEquals(7, lines.size());
        assertEquals(new UsedByLine("Round 5-gal · Purified", Quantity.ofUnits(1)), lines.get(0));
        assertEquals(new UsedByLine("Cap", Quantity.ofUnits(1)), lines.get(6));
    }

    @Test
    public void usedByShowsPerSaleLitersForWater() {
        InventoryItemViewModel vm = viewModel(CatalogSeedData.waterItem(CatalogSeedData.PURIFIED));

        List<UsedByLine> lines = vm.getUsedBy().getValue();

        assertEquals(4, lines.size());
        assertEquals(new UsedByLine("Round 5-gal · Purified", Quantity.ofMilli(18_900L)),
                lines.get(0));
        assertEquals(new UsedByLine("4 L · Purified", Quantity.ofUnits(4)), lines.get(2));
    }

    @Test
    public void usedByIsEmptyForAnItemNoRecipeUses() {
        InventoryItemViewModel vm = viewModel(CatalogSeedData.ITEM_FILTERS);

        assertTrue(vm.getUsedBy().getValue().isEmpty());
    }

    @Test
    public void offlineBlocksStockIn() {
        InventoryItemViewModel vm = viewModel("caps");
        network.setOnline(false);

        FormErrors errors = vm.stockIn("100", TODAY, "", "");

        assertTrue(errors.isEmpty());
        assertEquals(Quantity.ZERO, current(vm).getOnHand());
        assertEquals(0, vm.getHistory().getValue().size());
        assertEquals(InventoryMessage.ERROR_NEEDS_INTERNET,
                vm.getFormFailures().getValue().consume());
        assertNull(vm.getSaved().getValue());
    }

    @Test
    public void offlineBlocksAdjust() {
        InventoryItemViewModel vm = viewModel("caps");
        network.setOnline(false);

        vm.adjust(false, "3", AdjustReason.LOST, "");

        assertEquals(Quantity.ZERO, current(vm).getOnHand());
        assertEquals(InventoryMessage.ERROR_NEEDS_INTERNET,
                vm.getFormFailures().getValue().consume());
    }

    @Test
    public void failedWriteIsReportedAndLeavesTheSheetOpen() {
        InventoryItemViewModel vm = viewModel("caps");
        inventory.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));

        vm.stockIn("100", TODAY, "", "");

        assertEquals(InventoryMessage.ERROR_GENERIC, vm.getFormFailures().getValue().consume());
        assertNull(vm.getSaved().getValue());
        assertFalse(vm.getSaving().getValue());
    }

    @Test
    public void reorderLevelCanBeChanged() {
        InventoryItemViewModel vm = viewModel("caps");

        assertTrue(vm.submitReorderLevel("40").isEmpty());

        assertEquals(Quantity.ofUnits(40), current(vm).getReorderLevel());
        assertEquals(InventoryMessage.REORDER_SAVED, vm.getMessages().getValue().consume());
    }

    @Test
    public void reorderLevelRejectsBadValues() {
        InventoryItemViewModel vm = viewModel("caps");

        assertTrue(vm.submitReorderLevel("").has(InventoryInputError.REORDER_INVALID));
        assertTrue(vm.submitReorderLevel("-1").has(InventoryInputError.REORDER_INVALID));
        assertTrue(vm.submitReorderLevel("1.5").has(InventoryInputError.REORDER_INVALID));
    }

    @Test
    public void reorderLevelOfflineIsBlockedAndReported() {
        InventoryItemViewModel vm = viewModel("caps");
        network.setOnline(false);

        vm.submitReorderLevel("40");

        assertEquals(Quantity.ZERO, current(vm).getReorderLevel());
        assertEquals(InventoryMessage.ERROR_NEEDS_INTERNET, vm.getMessages().getValue().consume());
    }

    @Test
    public void lowStatusFollowsTheReorderLevel() {
        InventoryItemViewModel vm = viewModel("caps");
        assertFalse(current(vm).isLow());

        vm.submitReorderLevel("50");

        assertTrue(current(vm).isLow());
        assertEquals(item().getName(), current(vm).getName());
    }

    @Test
    public void stockInParsesCommaCostAndCleansTheNote() {
        InventoryItemViewModel vm = viewModel("caps");

        assertTrue(vm.stockIn("5", TODAY, "1,250.50", "  From   the \n supplier ").isEmpty());

        StockMovement movement = vm.getHistory().getValue().get(0);
        assertEquals(Long.valueOf(125_050L), movement.getCostCentavos());
        assertEquals("From the supplier", movement.getNote());
    }

    @Test
    public void adjustNoteSpacingIsCleaned() {
        InventoryItemViewModel vm = viewModel("caps");
        vm.stockIn("10", TODAY, "", "");

        assertTrue(vm.adjust(false, "3", AdjustReason.OTHER, "  Spilled   in   the  rain ").isEmpty());

        assertEquals("Spilled in the rain", vm.getHistory().getValue().get(0).getNote());
    }
}
