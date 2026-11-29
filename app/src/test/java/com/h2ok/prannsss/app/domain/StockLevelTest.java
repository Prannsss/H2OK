package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;

import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;

import org.junit.Test;

public class StockLevelTest {

    private static InventoryItem item(String onHand, String reorder) {
        return InventoryItem.of("caps", "Caps", QuantityUnit.PIECES, Quantity.parse(onHand),
                Quantity.parse(reorder), null);
    }

    @Test
    public void of_isLowOnlyBelowReorderLevel() {
        assertEquals(StockLevel.LOW, StockLevel.of(item("9", "10")));
        assertEquals(StockLevel.OK, StockLevel.of(item("10", "10")));
        assertEquals(StockLevel.OK, StockLevel.of(item("0", "0")));
    }

    @Test
    public void fillPercent_scalesAgainstTwiceReorderLevel() {
        assertEquals(0, StockLevel.fillPercent(item("0", "10")));
        assertEquals(25, StockLevel.fillPercent(item("5", "10")));
        assertEquals(50, StockLevel.fillPercent(item("10", "10")));
        assertEquals(100, StockLevel.fillPercent(item("20", "10")));
    }

    @Test
    public void fillPercent_isClamped() {
        assertEquals(100, StockLevel.fillPercent(item("500", "10")));
        assertEquals(0, StockLevel.fillPercent(item("-4", "10")));
    }

    @Test
    public void fillPercent_zeroReorderLevel() {
        assertEquals(100, StockLevel.fillPercent(item("1", "0")));
        assertEquals(0, StockLevel.fillPercent(item("0", "0")));
        assertEquals(0, StockLevel.fillPercent(item("-1", "0")));
    }
}
