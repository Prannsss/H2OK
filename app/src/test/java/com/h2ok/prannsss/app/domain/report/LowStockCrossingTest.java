package com.h2ok.prannsss.app.domain.report;

import static com.h2ok.prannsss.app.domain.report.ReportFixtures.item;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.InventoryItem;

import org.junit.Test;

import java.util.List;
import java.util.Set;

public class LowStockCrossingTest {

    @Test
    public void anItemThatDropsUnderItsLevelIsNotifiedOnce() {
        InventoryItem low = item("caps", "Caps", 3, 10);
        LowStockCrossing first = LowStockCrossing.detect(Set.of(), List.of(low));
        assertEquals(List.of(low), first.getNewlyLow());
        assertEquals(Set.of("caps"), first.getLowIds());

        LowStockCrossing second = LowStockCrossing.detect(first.getLowIds(), List.of(low));
        assertTrue(second.getNewlyLow().isEmpty());
        assertEquals(Set.of("caps"), second.getLowIds());
    }

    @Test
    public void staysQuietWhileStockKeepsFallingBelowTheLevel() {
        LowStockCrossing first = LowStockCrossing.detect(Set.of(), List.of(item("caps", "Caps", 9, 10)));
        LowStockCrossing again = LowStockCrossing.detect(first.getLowIds(), List.of(item("caps", "Caps", 2, 10)));
        assertTrue(again.getNewlyLow().isEmpty());
    }

    @Test
    public void anItemThatRecoversIsForgottenSoALaterDropNotifiesAgain() {
        Set<String> remembered = LowStockCrossing.detect(Set.of(), List.of(item("caps", "Caps", 3, 10))).getLowIds();

        LowStockCrossing restocked = LowStockCrossing.detect(remembered, List.of(item("caps", "Caps", 50, 10)));
        assertTrue(restocked.getNewlyLow().isEmpty());
        assertTrue(restocked.getLowIds().isEmpty());

        InventoryItem lowAgain = item("caps", "Caps", 4, 10);
        LowStockCrossing dropped = LowStockCrossing.detect(restocked.getLowIds(), List.of(lowAgain));
        assertEquals(List.of(lowAgain), dropped.getNewlyLow());
    }

    @Test
    public void exactlyAtTheLevelIsNotLowAndAZeroLevelNeverIs() {
        LowStockCrossing result = LowStockCrossing.detect(Set.of(),
                List.of(item("a", "A", 10, 10), item("b", "B", 0, 0)));
        assertTrue(result.getNewlyLow().isEmpty());
        assertTrue(result.getLowIds().isEmpty());
    }

    @Test
    public void onlyTheNewlyLowItemsAreReportedAmongSeveral() {
        InventoryItem old = item("old", "Old", 1, 10);
        InventoryItem fresh = item("fresh", "Fresh", 1, 10);
        InventoryItem fine = item("fine", "Fine", 99, 10);
        LowStockCrossing result = LowStockCrossing.detect(Set.of("old"), List.of(old, fresh, fine));
        assertEquals(List.of(fresh), result.getNewlyLow());
        assertEquals(Set.of("old", "fresh"), result.getLowIds());
    }

    @Test
    public void anItemRemovedFromInventoryLeavesTheRememberedSet() {
        LowStockCrossing result = LowStockCrossing.detect(Set.of("gone"), List.of());
        assertTrue(result.getLowIds().isEmpty());
    }
}
