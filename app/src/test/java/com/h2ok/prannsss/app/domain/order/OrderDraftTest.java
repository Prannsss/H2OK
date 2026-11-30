package com.h2ok.prannsss.app.domain.order;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import org.junit.Test;

import java.util.List;

public class OrderDraftTest {

    @Test
    public void startsEmptyPickupCash() {
        OrderDraft draft = OrderDraft.empty();
        assertTrue(draft.isEmpty());
        assertEquals(Fulfilment.PICKUP, draft.getFulfilment());
        assertEquals(PaymentMethod.CASH, draft.getPaymentMethod());
        assertEquals(0, draft.getBorrowedGallons());
    }

    @Test
    public void changesReturnNewDraftsAndLeaveTheOldOneAlone() {
        OrderDraft empty = OrderDraft.empty();
        OrderDraft one = empty.withSizeQuantity("round5", 2);
        assertTrue(empty.isEmpty());
        assertEquals(2, one.getSizeQuantity("round5"));
        assertNotEquals(empty, one);
        assertEquals(one, empty.withSizeQuantity("round5", 2));
    }

    @Test
    public void zeroRemovesAndNegativeIsRefused() {
        OrderDraft draft = OrderDraft.empty().withSizeQuantity("round5", 2).withAddonQuantity("cap", 1);
        assertTrue(draft.withSizeQuantity("round5", 0).getSizeQuantities().isEmpty());
        assertTrue(draft.withAddonQuantity("cap", 0).getAddonQuantities().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> draft.withSizeQuantity("round5", -1));
        assertThrows(IllegalArgumentException.class, () -> draft.withBorrowedGallons(-1));
    }

    @Test
    public void turnsIntoCartLinesWithTheSharedWaterType() {
        OrderDraft draft = OrderDraft.empty().withSizeQuantity("round5", 2).withSizeQuantity("jug4", 1)
                .withWaterType("purified").withAddonQuantity("cap", 3);
        assertEquals(List.of(CartLine.refill("round5", "purified", 2), CartLine.refill("jug4", "purified", 1),
                CartLine.addon("cap", 3)), draft.toCartLines());
        assertEquals(3, draft.containerCount());
        assertEquals(3, draft.lineCount());
    }

    @Test
    public void exposedMapsCannotBeChanged() {
        OrderDraft draft = OrderDraft.empty().withSizeQuantity("round5", 2);
        assertThrows(UnsupportedOperationException.class, () -> draft.getSizeQuantities().put("x", 1));
    }
}
