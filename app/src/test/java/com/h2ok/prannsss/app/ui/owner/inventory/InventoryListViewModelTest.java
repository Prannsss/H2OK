package com.h2ok.prannsss.app.ui.owner.inventory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

public class InventoryListViewModelTest {

    private static final Instant NOW = Instant.parse("2026-11-29T09:41:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeInventoryRepository inventory;
    private FakeCatalogRepository catalog;
    private FakeNetworkStatus network;
    private InventoryListViewModel viewModel;

    @Before
    public void setUp() {
        inventory = new FakeInventoryRepository();
        catalog = new FakeCatalogRepository();
        network = new FakeNetworkStatus();
    }

    private void createViewModel() {
        viewModel = new InventoryListViewModel(inventory, catalog,
                Clock.fixed(NOW, ZoneOffset.UTC), network);
    }

    private static InventoryItem caps(long onHand, long reorder, Instant lastIn) {
        return InventoryItem.of("caps", "Caps", QuantityUnit.PIECES, Quantity.ofUnits(onHand),
                Quantity.ofUnits(reorder), lastIn);
    }

    @Test
    public void seedsTheCatalogOnceOnOpen() {
        createViewModel();
        assertEquals(1, catalog.getSeedCount());
    }

    @Test
    public void listsItemsSortedByName() {
        inventory.seedItems();
        createViewModel();

        UiState<List<InventoryItem>> state = viewModel.getItems().getValue();
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        assertEquals(7, state.getData().size());
        assertEquals("Alkaline water", state.getData().get(0).getName());
    }

    @Test
    public void lowItemsShowInTheBannerCount() {
        inventory.putItem(caps(10, 50, null));
        inventory.putItem(InventoryItem.of("seals", "Seals", QuantityUnit.PIECES,
                Quantity.ofUnits(5), Quantity.ofUnits(20), null));
        inventory.putItem(InventoryItem.of("filters", "Filters", QuantityUnit.PIECES,
                Quantity.ofUnits(30), Quantity.ofUnits(5), null));
        createViewModel();

        assertEquals(Integer.valueOf(2), viewModel.getLowCount().getValue());
    }

    @Test
    public void noLowItemsMeansNoBanner() {
        inventory.putItem(caps(100, 50, null));
        createViewModel();

        assertEquals(Integer.valueOf(0), viewModel.getLowCount().getValue());
    }

    @Test
    public void lastStockInIsTheMostRecentAcrossItems() {
        inventory.putItem(caps(10, 5, NOW.minusSeconds(3L * 24 * 3600)));
        inventory.putItem(InventoryItem.of("seals", "Seals", QuantityUnit.PIECES,
                Quantity.ofUnits(5), Quantity.ofUnits(2), NOW.minusSeconds(10L * 24 * 3600)));
        createViewModel();

        assertEquals(new StockInSummary("Caps", 3), viewModel.getLastStockIn().getValue());
    }

    @Test
    public void lastStockInIsNullWhenNothingWasStockedIn() {
        inventory.seedItems();
        createViewModel();

        assertNull(viewModel.getLastStockIn().getValue());
    }

    @Test
    public void lastStockInTodayIsZeroDaysAgo() {
        inventory.putItem(caps(10, 5, NOW.minusSeconds(60)));
        createViewModel();

        assertEquals(0L, viewModel.getLastStockIn().getValue().getDaysAgo());
    }

    @Test
    public void addItemRejectsBlankName() {
        createViewModel();
        FormErrors errors = viewModel.addItem("   ", QuantityUnit.PIECES, "10");

        assertTrue(errors.has(InventoryInputError.NAME_EMPTY));
        assertEquals(0, itemCount());
    }

    @Test
    public void addItemRejectsTooLongName() {
        createViewModel();
        FormErrors errors = viewModel.addItem("x".repeat(41), QuantityUnit.PIECES, "10");

        assertTrue(errors.has(InventoryInputError.NAME_TOO_LONG));
    }

    @Test
    public void addItemRejectsBadReorderLevels() {
        createViewModel();
        assertTrue(viewModel.addItem("Filters", QuantityUnit.PIECES, "")
                .has(InventoryInputError.REORDER_INVALID));
        assertTrue(viewModel.addItem("Filters", QuantityUnit.PIECES, "abc")
                .has(InventoryInputError.REORDER_INVALID));
        assertTrue(viewModel.addItem("Filters", QuantityUnit.PIECES, "1.5")
                .has(InventoryInputError.REORDER_INVALID));
        assertTrue(viewModel.addItem("Filters", QuantityUnit.PIECES, "-2")
                .has(InventoryInputError.REORDER_INVALID));
        assertEquals(0, itemCount());
    }

    @Test
    public void addItemCreatesItemWithNothingOnHand() {
        createViewModel();
        FormErrors errors = viewModel.addItem("  Filters ", QuantityUnit.PIECES, "5");

        assertTrue(errors.isEmpty());
        InventoryItem created = viewModel.getItems().getValue().getData().get(0);
        assertEquals("Filters", created.getName());
        assertEquals(Quantity.ZERO, created.getOnHand());
        assertEquals(Quantity.ofUnits(5), created.getReorderLevel());
        assertFalse(created.getId().equals("new"));
        assertNotNull(viewModel.getItemAdded().getValue().consume());
        assertEquals(InventoryMessage.ITEM_ADDED, viewModel.getMessages().getValue().consume());
    }

    @Test
    public void addItemAcceptsDecimalLitersAndZeroReorder() {
        createViewModel();
        assertTrue(viewModel.addItem("Tank water", QuantityUnit.LITERS, "250.5").isEmpty());
        assertTrue(viewModel.addItem("Spare", QuantityUnit.PIECES, "0").isEmpty());
        assertEquals(2, itemCount());
    }

    @Test
    public void addItemOfflineIsBlocked() {
        createViewModel();
        network.setOnline(false);

        FormErrors errors = viewModel.addItem("Filters", QuantityUnit.PIECES, "5");

        assertTrue(errors.isEmpty());
        assertEquals(0, itemCount());
        assertEquals(InventoryMessage.ERROR_NEEDS_INTERNET,
                viewModel.getFormFailures().getValue().consume());
    }

    @Test
    public void addItemFailureIsReported() {
        createViewModel();
        inventory.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));

        viewModel.addItem("Filters", QuantityUnit.PIECES, "5");

        assertEquals(InventoryMessage.ERROR_GENERIC,
                viewModel.getFormFailures().getValue().consume());
        assertFalse(viewModel.getSaving().getValue());
    }

    @Test
    public void networkFailureIsReportedAsNeedsInternet() {
        createViewModel();
        inventory.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));

        viewModel.addItem("Filters", QuantityUnit.PIECES, "5");

        assertEquals(InventoryMessage.ERROR_NEEDS_INTERNET,
                viewModel.getFormFailures().getValue().consume());
    }

    private int itemCount() {
        UiState<List<InventoryItem>> state = viewModel.getItems().getValue();
        return state.getData() == null ? 0 : state.getData().size();
    }

    @Test
    public void addItemNameSpacingIsCleaned() {
        createViewModel();

        assertTrue(viewModel.addItem("  Filter   cartridges \n ", QuantityUnit.PIECES, "5").isEmpty());

        assertEquals("Filter cartridges", viewModel.getItems().getValue().getData().get(0).getName());
    }
}
