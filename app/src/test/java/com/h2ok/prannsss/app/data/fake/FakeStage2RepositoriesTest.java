package com.h2ok.prannsss.app.data.fake;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.domain.model.AdjustReason;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;

import org.junit.Rule;
import org.junit.Test;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public class FakeStage2RepositoriesTest {

    private static final Instant T1 = Instant.parse("2026-11-01T08:00:00Z");
    private static final Instant T2 = Instant.parse("2026-11-02T08:00:00Z");
    private static final Instant T3 = Instant.parse("2026-11-03T08:00:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private static Catalog catalogOf(FakeCatalogRepository repo) {
        return repo.observeCatalog().getValue().getValue();
    }

    @Test
    public void catalogStartsEmptyAndSeedsOnce() {
        FakeCatalogRepository repo = new FakeCatalogRepository();
        assertTrue(catalogOf(repo).allSizes().isEmpty());
        AtomicReference<Result<Boolean>> first = new AtomicReference<>();
        AtomicReference<Result<Boolean>> second = new AtomicReference<>();
        repo.ensureSeeded(first::set);
        repo.ensureSeeded(second::set);
        assertTrue(first.get().getValue());
        assertFalse(second.get().getValue());
        assertEquals(1, repo.getSeedCount());
        assertEquals(4, catalogOf(repo).allSizes().size());
        assertEquals(8, catalogOf(repo).allPrices().size());
    }

    @Test
    public void savePriceReplacesAndNotOfferedPairsStayOut() {
        FakeCatalogRepository repo = new FakeCatalogRepository();
        repo.ensureSeeded(r -> { });
        RefillPrice old = catalogOf(repo).findPrice("slim5", "purified").get();
        repo.savePrice(old.withPrice(3200), r -> assertTrue(r.isSuccess()));
        assertEquals(3200, catalogOf(repo).findPrice("slim5", "purified").get().getPriceCentavos());
        repo.savePrice(old.withActive(false), r -> { });
        assertFalse(catalogOf(repo).isOffered("slim5", "purified"));
    }

    @Test
    public void saveSizeWithNewIdGeneratesOne() {
        FakeCatalogRepository repo = new FakeCatalogRepository();
        ContainerSize draft = ContainerSize.of(CatalogRepository.NEW_ID, "20 L", "20 L",
                Quantity.ofUnits(20), "", 0, true);
        AtomicReference<Result<ContainerSize>> out = new AtomicReference<>();
        repo.saveSize(draft, out::set);
        String id = out.get().getValue().getId();
        assertNotEquals(CatalogRepository.NEW_ID, id);
        assertTrue(catalogOf(repo).findSize(id).isPresent());
    }

    @Test
    public void reorderRewritesSortOrder() {
        FakeCatalogRepository repo = new FakeCatalogRepository();
        repo.ensureSeeded(r -> { });
        repo.reorderSizes(List.of("jug10", "jug4", "slim5", "round5"), r -> assertTrue(r.isSuccess()));
        assertEquals("jug10", catalogOf(repo).allSizes().get(0).getId());
        assertEquals("round5", catalogOf(repo).allSizes().get(3).getId());
        repo.reorderSizes(List.of("nope"), r ->
                assertEquals(AppError.Kind.NOT_FOUND, r.getError().getKind()));
    }

    @Test
    public void catalogFailureIsReported() {
        FakeCatalogRepository repo = new FakeCatalogRepository();
        repo.setFailure(AppError.of(AppError.Kind.PERMISSION_DENIED, "no"));
        repo.ensureSeeded(r -> assertEquals(AppError.Kind.PERMISSION_DENIED, r.getError().getKind()));
        repo.savePrice(RefillPrice.of("a", "b", 1, true,
                com.h2ok.prannsss.app.domain.model.Recipe.empty()),
                r -> assertFalse(r.isSuccess()));
    }

    private static InventoryItem caps() {
        return InventoryItem.of("caps", "Caps", QuantityUnit.PIECES, Quantity.ZERO,
                Quantity.ofUnits(20), null);
    }

    @Test
    public void stockInThenAdjustUpdatesOnHandAndHistory() {
        FakeInventoryRepository repo = new FakeInventoryRepository();
        repo.putItem(caps());
        repo.record(StockMovement.stockIn("caps", Quantity.ofUnits(100), 2500L, T1, ""),
                r -> assertTrue(r.isSuccess()));
        repo.record(StockMovement.adjust("caps", Quantity.ofUnits(3).negate(),
                AdjustReason.DAMAGED, "", T2), r -> assertTrue(r.isSuccess()));
        InventoryItem item = repo.observeItems().getValue().getValue().get(0);
        assertEquals(Quantity.ofUnits(97), item.getOnHand());
        assertEquals(T1, item.getLastStockInAt());
        List<StockMovement> history = repo.observeMovements("caps", 10).getValue().getValue();
        assertEquals(2, history.size());
        assertEquals(StockMovementType.ADJUST, history.get(0).getType());
        assertEquals(StockMovementType.IN, history.get(1).getType());
    }

    @Test
    public void movementsLiveDataUpdatesAndRespectsLimit() {
        FakeInventoryRepository repo = new FakeInventoryRepository();
        repo.putItem(caps());
        androidx.lifecycle.LiveData<Result<List<StockMovement>>> live =
                repo.observeMovements("caps", 2);
        assertTrue(live.getValue().getValue().isEmpty());
        repo.record(StockMovement.stockIn("caps", Quantity.ofUnits(1), null, T1, ""), r -> { });
        repo.record(StockMovement.stockIn("caps", Quantity.ofUnits(2), null, T2, ""), r -> { });
        repo.record(StockMovement.stockIn("caps", Quantity.ofUnits(3), null, T3, ""), r -> { });
        List<StockMovement> list = live.getValue().getValue();
        assertEquals(2, list.size());
        assertEquals(T3, list.get(0).getAt());
        assertEquals(T2, list.get(1).getAt());
    }

    @Test
    public void recordForUnknownItemFailsAndSaleIsRefused() {
        FakeInventoryRepository repo = new FakeInventoryRepository();
        repo.record(StockMovement.stockIn("ghost", Quantity.ofUnits(1), null, T1, ""), r ->
                assertEquals(AppError.Kind.NOT_FOUND, r.getError().getKind()));
        repo.putItem(caps());
        repo.record(StockMovement.sale("caps", Quantity.ofUnits(1), "", T1), r ->
                assertEquals(AppError.Kind.INVALID_INPUT, r.getError().getKind()));
    }

    @Test
    public void saveItemNeverOverwritesOnHand() {
        FakeInventoryRepository repo = new FakeInventoryRepository();
        repo.putItem(caps());
        repo.record(StockMovement.stockIn("caps", Quantity.ofUnits(50), null, T1, ""), r -> { });
        InventoryItem edit = InventoryItem.of("caps", "Bottle caps", QuantityUnit.PIECES,
                Quantity.ofUnits(999), Quantity.ofUnits(30), null);
        repo.saveItem(edit, r -> assertTrue(r.isSuccess()));
        InventoryItem saved = repo.observeItems().getValue().getValue().get(0);
        assertEquals("Bottle caps", saved.getName());
        assertEquals(Quantity.ofUnits(30), saved.getReorderLevel());
        assertEquals(Quantity.ofUnits(50), saved.getOnHand());
        assertEquals(T1, saved.getLastStockInAt());
    }

    @Test
    public void saveItemWithNewIdCreatesZeroOnHandItem() {
        FakeInventoryRepository repo = new FakeInventoryRepository();
        InventoryItem draft = InventoryItem.of(InventoryRepository.NEW_ID, "Filters",
                QuantityUnit.PIECES, Quantity.ofUnits(5), Quantity.ZERO, null);
        AtomicReference<Result<InventoryItem>> out = new AtomicReference<>();
        repo.saveItem(draft, out::set);
        assertNotEquals(InventoryRepository.NEW_ID, out.get().getValue().getId());
        assertTrue(out.get().getValue().getOnHand().isZero());
    }

    @Test
    public void seededItemsAreSortedByName() {
        FakeInventoryRepository repo = new FakeInventoryRepository();
        repo.seedItems();
        List<InventoryItem> items = repo.observeItems().getValue().getValue();
        assertEquals(7, items.size());
        assertEquals("Alkaline water", items.get(0).getName());
    }
}
