package com.h2ok.prannsss.app.ui.owner.inventory;

import static org.junit.Assert.assertEquals;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;

import org.junit.Rule;
import org.junit.Test;

public class LowStockCounterTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private static InventoryItem item(String id, long onHand, long reorder) {
        return InventoryItem.of(id, id, QuantityUnit.PIECES, Quantity.ofUnits(onHand),
                Quantity.ofUnits(reorder), null);
    }

    @Test
    public void countsOnlyItemsBelowTheirReorderLevel() {
        FakeInventoryRepository repository = new FakeInventoryRepository();
        repository.putItem(item("caps", 10, 50));
        repository.putItem(item("seals", 50, 50));
        repository.putItem(item("filters", 0, 0));
        LowStockCounter counter = new LowStockCounter(repository);
        int[] latest = {-1};
        Observer<Integer> observer = count -> latest[0] = count;
        counter.getLowCount().observeForever(observer);

        assertEquals(1, latest[0]);
        counter.getLowCount().removeObserver(observer);
    }

    @Test
    public void followsStockChanges() {
        FakeInventoryRepository repository = new FakeInventoryRepository();
        repository.putItem(item("caps", 10, 50));
        LowStockCounter counter = new LowStockCounter(repository);
        int[] latest = {-1};
        Observer<Integer> observer = count -> latest[0] = count;
        counter.getLowCount().observeForever(observer);
        assertEquals(1, latest[0]);

        repository.putItem(item("caps", 60, 50));
        assertEquals(0, latest[0]);

        repository.putItem(item("seals", 1, 5));
        assertEquals(1, latest[0]);
        counter.getLowCount().removeObserver(observer);
    }

    @Test
    public void noItemsMeansZero() {
        LowStockCounter counter = new LowStockCounter(new FakeInventoryRepository());
        int[] latest = {-1};
        Observer<Integer> observer = count -> latest[0] = count;
        counter.getLowCount().observeForever(observer);

        assertEquals(0, latest[0]);
        counter.getLowCount().removeObserver(observer);
    }
}
