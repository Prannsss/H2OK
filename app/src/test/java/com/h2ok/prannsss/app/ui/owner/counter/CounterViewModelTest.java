package com.h2ok.prannsss.app.ui.owner.counter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.List;

public class CounterViewModelTest {

    private static final CartLine ROUND_PURIFIED =
            CartLine.refill(CatalogSeedData.ROUND5, CatalogSeedData.PURIFIED, 1);
    private static final CartLine SLIM_MINERAL =
            CartLine.refill(CatalogSeedData.SLIM5, CatalogSeedData.MINERAL, 1);
    private static final CartLine CAP = CartLine.addon(CatalogSeedData.ADDON_CAP, 1);

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeCatalogRepository catalog;
    private FakeStationRepository station;
    private FakeNetworkStatus network;
    private CounterViewModel viewModel;

    @Before
    public void setUp() {
        catalog = new FakeCatalogRepository();
        station = new FakeStationRepository();
        network = new FakeNetworkStatus();
    }

    private void create() {
        viewModel = new CounterViewModel(catalog, station, network);
    }

    private void createSeeded() {
        catalog.ensureSeeded(result -> { });
        create();
    }

    private List<CounterTile> tiles() {
        UiState<List<CounterTile>> state = viewModel.getTiles().getValue();
        assertNotNull(state);
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        return state.getData();
    }

    @Test
    public void tilesAreOfferedRefillsThenAddOns() {
        createSeeded();

        List<CounterTile> tiles = tiles();

        // Round and slim in 3 water types, 2 jugs in purified, 2 add-ons.
        assertEquals(10, tiles.size());
        assertEquals("Round 5-gal", tiles.get(0).getTitle());
        assertEquals("Purified", tiles.get(0).getSubtitle());
        assertEquals(3_000L, tiles.get(0).getPriceCentavos());
        CounterTile last = tiles.get(tiles.size() - 1);
        assertEquals("Cap", last.getTitle());
        assertNull(last.getSubtitle());
        assertEquals(500L, last.getPriceCentavos());
    }

    @Test
    public void inactiveAndNotOfferedProductsHaveNoTile() {
        createSeeded();
        AddonProduct cap = catalog.observeCatalog().getValue().getValue()
                .findAddon(CatalogSeedData.ADDON_CAP).orElseThrow();
        catalog.saveAddon(cap.withActive(false), r -> { });

        assertEquals(9, tiles().size());
        assertTrue(tiles().stream().noneMatch(t -> t.getTitle().equals("Cap")));
    }

    @Test
    public void emptyCatalogIsSeededOnceWhenOnline() {
        create();

        assertEquals(1, catalog.getSeedCount());
        assertEquals(10, tiles().size());
    }

    @Test
    public void emptyCatalogOfflineShowsNothingToSellWithoutSeeding() {
        network.setOnline(false);
        create();

        assertEquals(0, catalog.getSeedCount());
        assertTrue(tiles().isEmpty());
    }

    @Test
    public void failedSeedingOnAnEmptyCatalogIsAnError() {
        catalog.setFailure(AppError.of(AppError.Kind.PERMISSION_DENIED, "no"));
        create();

        UiState<List<CounterTile>> state = viewModel.getTiles().getValue();
        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertNotNull(state.getError());
    }

    @Test
    public void tapAddsOneAndTappingAgainIncrements() {
        createSeeded();

        viewModel.add(ROUND_PURIFIED);
        assertEquals(1, viewModel.getCart().getValue().countOf(ROUND_PURIFIED.getRefId()));
        viewModel.add(ROUND_PURIFIED);

        CartSummary cart = viewModel.getCart().getValue();
        assertEquals(2, cart.countOf(ROUND_PURIFIED.getRefId()));
        assertEquals(2, cart.getItemCount());
        assertEquals(6_000L, cart.getTotalCentavos());
    }

    @Test
    public void walkInCartTotalsPesos65() {
        createSeeded();

        viewModel.add(ROUND_PURIFIED);
        viewModel.add(ROUND_PURIFIED);
        viewModel.add(CAP);

        CartSummary cart = viewModel.getCart().getValue();
        assertEquals(6_500L, cart.getTotalCentavos());
        assertEquals(3, cart.getItemCount());
        assertEquals(2, cart.getEntries().size());
        assertEquals("Round 5-gal · Purified", cart.getEntries().get(0).getName());
        assertEquals(6_000L, cart.getEntries().get(0).getLineTotalCentavos());
        assertEquals("Cap", cart.getEntries().get(1).getName());
    }

    @Test
    public void decrementTakesOneOffAndDropsTheLineAtZero() {
        createSeeded();
        viewModel.add(ROUND_PURIFIED);
        viewModel.add(ROUND_PURIFIED);

        viewModel.decrement(ROUND_PURIFIED);
        assertEquals(1, viewModel.getCart().getValue().countOf(ROUND_PURIFIED.getRefId()));
        viewModel.decrement(ROUND_PURIFIED);

        assertTrue(viewModel.getCart().getValue().isEmpty());
        assertEquals(0L, viewModel.getCart().getValue().getTotalCentavos());
    }

    @Test
    public void removeDropsTheWholeLine() {
        createSeeded();
        viewModel.add(ROUND_PURIFIED);
        viewModel.add(ROUND_PURIFIED);
        viewModel.add(CAP);

        viewModel.remove(ROUND_PURIFIED);

        CartSummary cart = viewModel.getCart().getValue();
        assertEquals(1, cart.getEntries().size());
        assertEquals(500L, cart.getTotalCentavos());
    }

    @Test
    public void clearEmptiesTheCart() {
        createSeeded();
        viewModel.add(ROUND_PURIFIED);
        viewModel.add(SLIM_MINERAL);

        viewModel.clear();

        assertTrue(viewModel.getCart().getValue().isEmpty());
        assertNull(viewModel.saleContext());
    }

    @Test
    public void aProductThatIsNotOnTheCounterIsIgnored() {
        createSeeded();

        viewModel.add(CartLine.addon("doesNotExist", 1));

        assertTrue(viewModel.getCart().getValue().isEmpty());
    }

    @Test
    public void aLineStopsAtTheMaximum() {
        createSeeded();

        for (int i = 0; i < CounterViewModel.MAX_PER_LINE + 5; i++) {
            viewModel.add(CAP);
        }

        assertEquals(CounterViewModel.MAX_PER_LINE, viewModel.getCart().getValue().countOf(CAP.getRefId()));
    }

    @Test
    public void saleContextFreezesTheCartAndTotal() {
        createSeeded();
        viewModel.add(ROUND_PURIFIED);
        viewModel.add(ROUND_PURIFIED);
        viewModel.add(CAP);

        SaleContext sale = viewModel.saleContext();

        assertNotNull(sale);
        assertEquals(6_500L, sale.getTotalCentavos());
        assertEquals(3, sale.getCart().totalCount());
    }

    @Test
    public void productsTurnedOffLeaveTheCartWithANote() {
        createSeeded();
        viewModel.add(ROUND_PURIFIED);
        viewModel.add(CAP);
        AddonProduct cap = catalog.observeCatalog().getValue().getValue()
                .findAddon(CatalogSeedData.ADDON_CAP).orElseThrow();

        catalog.saveAddon(cap.withActive(false), r -> { });

        CartSummary cart = viewModel.getCart().getValue();
        assertEquals(1, cart.getEntries().size());
        assertEquals(CounterMessage.ITEMS_NO_LONGER_OFFERED,
                viewModel.getMessages().getValue().peek());
    }

    @Test
    public void aPriceChangeShowsOnTheCartAtOnce() {
        createSeeded();
        viewModel.add(CAP);
        AddonProduct cap = catalog.observeCatalog().getValue().getValue()
                .findAddon(CatalogSeedData.ADDON_CAP).orElseThrow();

        catalog.saveAddon(cap.withPrice(700L), r -> { });

        assertEquals(700L, viewModel.getCart().getValue().getTotalCentavos());
        assertFalse(viewModel.getCart().getValue().isEmpty());
    }
}
