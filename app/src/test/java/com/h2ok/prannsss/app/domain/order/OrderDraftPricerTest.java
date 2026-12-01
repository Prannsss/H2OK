package com.h2ok.prannsss.app.domain.order;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import com.h2ok.prannsss.app.domain.NotOfferedException;
import com.h2ok.prannsss.app.domain.PriceBreakdown;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.Fulfilment;

import org.junit.Test;

public class OrderDraftPricerTest {

    private final OrderDraftPricer pricer = new OrderDraftPricer(new PriceCalculator());

    private PriceBreakdown price(OrderDraft draft) {
        return pricer.price(draft, SeedCatalog.catalog(), SeedCatalog.fees());
    }

    private static OrderDraft threeRound() {
        return OrderDraft.empty().withSizeQuantity(SeedCatalog.ROUND5, 3).withWaterType(SeedCatalog.PURIFIED);
    }

    @Test
    public void threeFiveGallonPurifiedDeliveryIsPesos120() {
        PriceBreakdown b = price(threeRound().withFulfilment(Fulfilment.DELIVERY));
        assertEquals(9_000L, b.getSubtotalCentavos());
        assertEquals(3_000L, b.getDeliveryFeeCentavos());
        assertEquals(12_000L, b.getTotalCentavos());
    }

    @Test
    public void twoRoundAndOneFourLiterIsPesos70BeforeDeliveryFee() {
        OrderDraft draft = OrderDraft.empty().withSizeQuantity(SeedCatalog.ROUND5, 2)
                .withSizeQuantity(SeedCatalog.JUG4, 1).withWaterType(SeedCatalog.PURIFIED);
        PriceBreakdown b = price(draft);
        assertEquals(7_000L, b.getSubtotalCentavos());
        assertEquals(7_000L, b.getTotalCentavos());
    }

    @Test
    public void depositIsChargedPerBorrowedGallon() {
        PriceBreakdown b = price(threeRound().withFulfilment(Fulfilment.DELIVERY).withBorrowedGallons(2));
        assertEquals(30_000L, b.getDepositCentavos());
        assertEquals(12_000L + 30_000L, b.getTotalCentavos());
        assertEquals(2, b.getBorrowedGallons());
    }

    @Test
    public void fetchAndRefillChargesTheFetchFeePerContainer() {
        PriceBreakdown b = price(threeRound().withFulfilment(Fulfilment.FETCH_REFILL));
        assertEquals(3_000L, b.getFetchFeeCentavos());
        assertEquals(0L, b.getDeliveryFeeCentavos());
        assertEquals(12_000L, b.getTotalCentavos());
    }

    @Test
    public void addOnsArePriced() {
        PriceBreakdown b = price(OrderDraft.empty().withAddonQuantity(SeedCatalog.CAP, 2));
        assertEquals(1_000L, b.getTotalCentavos());
    }

    @Test
    public void aSizeAndTypeThatIsNotOfferedIsRefused() {
        OrderDraft draft = OrderDraft.empty().withSizeQuantity(SeedCatalog.JUG4, 1)
                .withWaterType(SeedCatalog.MINERAL);
        assertThrows(NotOfferedException.class, () -> price(draft));
    }

    @Test
    public void anEmptyDraftIsRefused() {
        OrderDraftException e = assertThrows(OrderDraftException.class, () -> price(OrderDraft.empty()));
        assertEquals(OrderDraftException.Reason.EMPTY, e.getReason());
    }

    @Test
    public void quoteOfAnEmptyDraftIsNull() {
        assertNull(pricer.quote(OrderDraft.empty(), SeedCatalog.catalog(), SeedCatalog.fees()));
    }

    @Test
    public void moreThanSixLinesIsRefused() {
        OrderDraft draft = OrderDraft.empty();
        for (int i = 0; i < 7; i++) {
            draft = draft.withAddonQuantity("addon" + i, 1);
        }
        OrderDraft seven = draft;
        OrderDraftException e = assertThrows(OrderDraftException.class, () -> price(seven));
        assertEquals(OrderDraftException.Reason.TOO_MANY_LINES, e.getReason());
    }

    @Test
    public void sixLinesAreAllowed() {
        OrderDraft draft = OrderDraft.empty().withWaterType(SeedCatalog.PURIFIED)
                .withSizeQuantity(SeedCatalog.ROUND5, 1).withSizeQuantity(SeedCatalog.SLIM5, 1)
                .withSizeQuantity(SeedCatalog.JUG4, 1).withSizeQuantity(SeedCatalog.JUG10, 1)
                .withAddonQuantity(SeedCatalog.CAP, 1).withAddonQuantity(SeedCatalog.NEW_CONTAINER, 1);
        assertEquals(6, draft.lineCount());
        assertEquals(3_000L + 3_000L + 1_000L + 1_800L + 500L + 20_000L, price(draft).getTotalCentavos());
    }

    @Test
    public void containersWithoutAWaterTypeAreRefused() {
        OrderDraft draft = OrderDraft.empty().withSizeQuantity(SeedCatalog.ROUND5, 1);
        OrderDraftException e = assertThrows(OrderDraftException.class, () -> price(draft));
        assertEquals(OrderDraftException.Reason.MISSING_WATER_TYPE, e.getReason());
    }

    @Test
    public void cannotBorrowMoreGallonsThanFiveGallonContainers() {
        OrderDraft draft = OrderDraft.empty().withSizeQuantity(SeedCatalog.ROUND5, 1)
                .withSizeQuantity(SeedCatalog.JUG4, 2).withWaterType(SeedCatalog.PURIFIED)
                .withBorrowedGallons(2);
        OrderDraftException e = assertThrows(OrderDraftException.class, () -> price(draft));
        assertEquals(OrderDraftException.Reason.BORROW_EXCEEDS_GALLONS, e.getReason());
        assertEquals(1, OrderDraftPricer.gallonContainerCount(draft, SeedCatalog.catalog()));
    }
}
