package com.h2ok.prannsss.app.domain.order;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.RefillPrice;

import org.junit.Test;

import java.util.List;

public class ReorderBuilderTest {

    private final ReorderBuilder reorder = new ReorderBuilder();
    private final OrderDraftPricer pricer = new OrderDraftPricer(new PriceCalculator());

    /** An old order: 2 round purified at the old price of 28 pesos, plus a cap, delivered. */
    private static Order oldOrder(List<OrderLine> lines, long subtotal) {
        Order base = AppOrderFixtures.placedDelivery();
        return base.toBuilder().lines(lines).subtotalCentavos(subtotal)
                .deliveryFeeCentavos(2_000L).totalCentavos(subtotal + 2_000L).build();
    }

    private static Order twoRoundAndCap() {
        return oldOrder(List.of(
                OrderLine.of(LineKind.REFILL, "round5_purified", "Round 5-gal · Purified", 2, 2_800L),
                OrderLine.of(LineKind.ADDON, SeedCatalog.CAP, "Cap", 1, 400L)), 6_000L);
    }

    @Test
    public void reordersAtTodaysPrices() {
        ReorderResult result = reorder.build(twoRoundAndCap(), SeedCatalog.catalog());
        assertTrue(result.getDropped().isEmpty());
        OrderDraft draft = result.getDraft();
        assertEquals(2, draft.getSizeQuantity(SeedCatalog.ROUND5));
        assertEquals(SeedCatalog.PURIFIED, draft.getWaterTypeId());
        assertEquals(1, draft.getAddonQuantity(SeedCatalog.CAP));
        assertEquals(Fulfilment.DELIVERY, draft.getFulfilment());
        assertNull(draft.getSlot());
        assertEquals("12 Rizal St", draft.getAddress().getLine());
        // Today's prices: 2 x 30 + 5 cap + 2 x 10 delivery, not the old 28 and 4.
        assertEquals(6_500L + 2_000L,
                pricer.price(draft, SeedCatalog.catalog(), SeedCatalog.fees()).getTotalCentavos());
    }

    @Test
    public void dropsItemsThatAreNoLongerOffered() {
        Catalog withoutCapAndRound = Catalog.of(SeedCatalog.sizes(), SeedCatalog.types(),
                SeedCatalog.replace(SeedCatalog.prices(), p -> p.getId().equals("round5_purified"),
                        SeedCatalog.price(SeedCatalog.ROUND5, SeedCatalog.PURIFIED).withActive(false)),
                SeedCatalog.replace(SeedCatalog.addons(), a -> a.getId().equals(SeedCatalog.CAP),
                        SeedCatalog.addons().get(0).withActive(false)));
        Order past = oldOrder(List.of(
                OrderLine.of(LineKind.REFILL, "round5_purified", "Round 5-gal · Purified", 2, 2_800L),
                OrderLine.of(LineKind.REFILL, "slim5_purified", "Slim 5-gal · Purified", 1, 2_800L),
                OrderLine.of(LineKind.ADDON, SeedCatalog.CAP, "Cap", 1, 400L)), 8_800L);

        ReorderResult result = reorder.build(past, withoutCapAndRound);

        assertEquals(1, result.getDraft().getSizeQuantity(SeedCatalog.SLIM5));
        assertEquals(0, result.getDraft().getSizeQuantity(SeedCatalog.ROUND5));
        assertEquals(0, result.getDraft().getAddonQuantity(SeedCatalog.CAP));
        assertEquals(2, result.getDropped().size());
        assertEquals("Round 5-gal · Purified", result.getDropped().get(0).getName());
        assertEquals(2, result.getDropped().get(0).getQuantity());
        assertEquals(ReorderResult.Reason.NOT_OFFERED, result.getDropped().get(0).getReason());
        assertEquals("Cap", result.getDropped().get(1).getName());
        assertTrue(result.hasItems());
    }

    @Test
    public void everythingDroppedGivesAnEmptyDraft() {
        Order past = oldOrder(List.of(
                OrderLine.of(LineKind.REFILL, "gone_purified", "Gone", 1, 1_000L)), 1_000L);
        ReorderResult result = reorder.build(past, SeedCatalog.catalog());
        assertFalse(result.hasItems());
        assertEquals(1, result.getDropped().size());
    }

    @Test
    public void aSecondWaterTypeIsDroppedBecauseTheDraftKeepsOne() {
        Order past = oldOrder(List.of(
                OrderLine.of(LineKind.REFILL, "round5_purified", "Round 5-gal · Purified", 1, 3_000L),
                OrderLine.of(LineKind.REFILL, "slim5_mineral", "Slim 5-gal · Mineral", 1, 3_500L)), 6_500L);
        ReorderResult result = reorder.build(past, SeedCatalog.catalog());
        assertEquals(SeedCatalog.PURIFIED, result.getDraft().getWaterTypeId());
        assertEquals(ReorderResult.Reason.DIFFERENT_WATER_TYPE, result.getDropped().get(0).getReason());
    }

    @Test
    public void borrowedGallonsAreKeptButNeverExceedTheContainers() {
        Order past = twoRoundAndCap().toBuilder().borrowedGallons(2).depositCentavos(30_000L)
                .totalCentavos(6_000L + 2_000L + 30_000L).build();
        assertEquals(2, reorder.build(past, SeedCatalog.catalog()).getDraft().getBorrowedGallons());

        Catalog noRound = Catalog.of(SeedCatalog.sizes(), SeedCatalog.types(),
                SeedCatalog.replace(SeedCatalog.prices(), p -> p.getId().equals("round5_purified"),
                        SeedCatalog.price(SeedCatalog.ROUND5, SeedCatalog.PURIFIED).withActive(false)),
                SeedCatalog.addons());
        Order withSlim = past.toBuilder().lines(List.of(
                OrderLine.of(LineKind.REFILL, "round5_purified", "Round", 1, 3_000L),
                OrderLine.of(LineKind.REFILL, "jug4_purified", "4 L", 1, 1_000L))).subtotalCentavos(4_000L)
                .totalCentavos(4_000L + 2_000L + 30_000L).build();
        assertEquals(0, reorder.build(withSlim, noRound).getDraft().getBorrowedGallons());
    }

    @Test
    public void keepsThePaymentMethod() {
        Order past = twoRoundAndCap();
        assertEquals(PaymentMethod.CASH, reorder.build(past, SeedCatalog.catalog()).getDraft().getPaymentMethod());
        AddonProduct unused = SeedCatalog.addons().get(0);
        RefillPrice unusedPrice = SeedCatalog.price(SeedCatalog.ROUND5, SeedCatalog.PURIFIED);
        assertEquals("cap", unused.getId());
        assertEquals("round5_purified", unusedPrice.getId());
    }
}
