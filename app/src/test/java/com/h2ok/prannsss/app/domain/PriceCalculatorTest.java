package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.WaterType;

import org.junit.Test;

import java.util.List;

public class PriceCalculatorTest {

    private final PriceCalculator calculator = new PriceCalculator();
    private final Catalog catalog = SeedCatalog.catalog();
    private final Fees fees = SeedCatalog.fees();

    private PriceBreakdown price(List<CartLine> cart, Fulfilment f, int borrowed) {
        return calculator.price(catalog, fees, cart, f, borrowed);
    }

    @Test
    public void delivery_threeRoundPurified_is120Pesos() {
        PriceBreakdown b = price(List.of(CartLine.refill("round5", "purified", 3)), Fulfilment.DELIVERY, 0);
        assertEquals(9_000L, b.getSubtotalCentavos());
        assertEquals(3_000L, b.getDeliveryFeeCentavos());
        assertEquals(12_000L, b.getTotalCentavos());
        assertEquals(3, b.getContainerCount());
    }

    @Test
    public void pickup_twoRoundPlusJug4_subtotalIs70Pesos() {
        PriceBreakdown b = price(List.of(CartLine.refill("round5", "purified", 2),
                CartLine.refill("jug4", "purified", 1)), Fulfilment.PICKUP, 0);
        assertEquals(7_000L, b.getSubtotalCentavos());
        assertEquals(7_000L, b.getTotalCentavos());
        assertEquals(0L, b.getDeliveryFeeCentavos());
    }

    @Test
    public void walkIn_twoRoundPlusCap_is65PesosAndChangeIs35() {
        PriceBreakdown b = price(List.of(CartLine.refill("round5", "purified", 2), CartLine.addon("cap", 1)),
                Fulfilment.PICKUP, 0);
        assertEquals(6_500L, b.getTotalCentavos());
        assertEquals(3_500L, ChangeCalculator.change(b.getTotalCentavos(), 10_000L));
    }

    @Test
    public void fetchRefill_addsFetchFeePerContainer() {
        PriceBreakdown b = price(List.of(CartLine.refill("round5", "purified", 2)), Fulfilment.FETCH_REFILL, 0);
        assertEquals(2_000L, b.getFetchFeeCentavos());
        assertEquals(0L, b.getDeliveryFeeCentavos());
        assertEquals(8_000L, b.getTotalCentavos());
    }

    @Test
    public void borrowedGallons_addDeposit() {
        PriceBreakdown b = price(List.of(CartLine.refill("round5", "purified", 3)), Fulfilment.PICKUP, 2);
        assertEquals(30_000L, b.getDepositCentavos());
        assertEquals(2, b.getBorrowedGallons());
        assertEquals(39_000L, b.getTotalCentavos());
    }

    @Test
    public void borrowedMoreThanContainers_rejected() {
        List<CartLine> cart = List.of(CartLine.refill("round5", "purified", 2));
        assertThrows(IllegalArgumentException.class, () -> price(cart, Fulfilment.PICKUP, 3));
        assertThrows(IllegalArgumentException.class, () -> price(cart, Fulfilment.PICKUP, -1));
    }

    @Test
    public void addons_doNotCountAsContainers() {
        List<CartLine> cart = List.of(CartLine.refill("round5", "purified", 1), CartLine.addon("cap", 4));
        PriceBreakdown b = price(cart, Fulfilment.DELIVERY, 0);
        assertEquals(1, b.getContainerCount());
        assertEquals(1_000L, b.getDeliveryFeeCentavos());
        assertEquals(0, b.getLines().get(1).getContainerCount());
        assertThrows(IllegalArgumentException.class, () -> price(cart, Fulfilment.PICKUP, 2));
    }

    @Test
    public void addonOnlyCart_hasNoContainersAndNoFees() {
        PriceBreakdown b = price(List.of(CartLine.addon("newContainer5", 1)), Fulfilment.DELIVERY, 0);
        assertEquals(0, b.getContainerCount());
        assertEquals(20_000L, b.getTotalCentavos());
    }

    @Test
    public void emptyCart_rejected() {
        assertThrows(IllegalArgumentException.class, () -> price(List.of(), Fulfilment.PICKUP, 0));
    }

    @Test
    public void inactivePrice_notOffered() {
        Catalog c = Catalog.of(SeedCatalog.sizes(), SeedCatalog.types(),
                SeedCatalog.replace(SeedCatalog.prices(), p -> p.getId().equals("round5_mineral"),
                        SeedCatalog.price("round5", "mineral").withActive(false)),
                SeedCatalog.addons());
        NotOfferedException e = assertThrows(NotOfferedException.class, () -> calculator.price(c, fees,
                List.of(CartLine.refill("round5", "mineral", 1)), Fulfilment.PICKUP, 0));
        assertEquals("round5_mineral", e.getRefId());
    }

    @Test
    public void inactiveSize_notOffered() {
        ContainerSize slim = SeedCatalog.sizes().get(1).withActive(false);
        Catalog c = Catalog.of(SeedCatalog.replace(SeedCatalog.sizes(), s -> s.getId().equals("slim5"), slim),
                SeedCatalog.types(), SeedCatalog.prices(), SeedCatalog.addons());
        assertThrows(NotOfferedException.class, () -> calculator.price(c, fees,
                List.of(CartLine.refill("slim5", "purified", 1)), Fulfilment.PICKUP, 0));
    }

    @Test
    public void inactiveWaterType_notOffered() {
        WaterType alk = SeedCatalog.types().get(2).withActive(false);
        Catalog c = Catalog.of(SeedCatalog.sizes(),
                SeedCatalog.replace(SeedCatalog.types(), t -> t.getId().equals("alkaline"), alk),
                SeedCatalog.prices(), SeedCatalog.addons());
        assertThrows(NotOfferedException.class, () -> calculator.price(c, fees,
                List.of(CartLine.refill("round5", "alkaline", 1)), Fulfilment.PICKUP, 0));
    }

    @Test
    public void unknownPair_notOffered() {
        assertThrows(NotOfferedException.class, () -> price(List.of(CartLine.refill("jug4", "mineral", 1)),
                Fulfilment.PICKUP, 0));
        assertThrows(NotOfferedException.class, () -> price(List.of(CartLine.refill("nope", "purified", 1)),
                Fulfilment.PICKUP, 0));
    }

    @Test
    public void inactiveOrUnknownAddon_notOffered() {
        AddonProduct cap = SeedCatalog.addons().get(0).withActive(false);
        Catalog c = Catalog.of(SeedCatalog.sizes(), SeedCatalog.types(), SeedCatalog.prices(),
                SeedCatalog.replace(SeedCatalog.addons(), a -> a.getId().equals("cap"), cap));
        NotOfferedException e = assertThrows(NotOfferedException.class, () -> calculator.price(c, fees,
                List.of(CartLine.addon("cap", 1)), Fulfilment.PICKUP, 0));
        assertEquals("cap", e.getRefId());
        assertThrows(NotOfferedException.class, () -> price(List.of(CartLine.addon("ghost", 1)),
                Fulfilment.PICKUP, 0));
    }

    @Test
    public void priceChange_doesNotAlterEarlierBreakdown() {
        List<CartLine> cart = List.of(CartLine.refill("slim5", "purified", 2));
        PriceBreakdown before = price(cart, Fulfilment.PICKUP, 0);

        RefillPrice slim32 = SeedCatalog.price("slim5", "purified").withPrice(3_200L);
        Catalog changed = Catalog.of(SeedCatalog.sizes(), SeedCatalog.types(),
                SeedCatalog.replace(SeedCatalog.prices(), p -> p.getId().equals("slim5_purified"), slim32),
                SeedCatalog.addons());
        PriceBreakdown after = calculator.price(changed, fees, cart, Fulfilment.PICKUP, 0);

        assertEquals(3_000L, before.getLines().get(0).getUnitPriceCentavos());
        assertEquals(6_000L, before.getTotalCentavos());
        assertEquals(3_200L, after.getLines().get(0).getUnitPriceCentavos());
        assertEquals(6_400L, after.getTotalCentavos());
    }

    @Test
    public void duplicateLines_areMergedInFirstAppearanceOrder() {
        PriceBreakdown b = price(List.of(CartLine.refill("round5", "purified", 1),
                CartLine.addon("cap", 1),
                CartLine.refill("round5", "purified", 2),
                CartLine.addon("cap", 2)), Fulfilment.PICKUP, 0);
        assertEquals(2, b.getLines().size());
        assertEquals("round5_purified", b.getLines().get(0).getRefId());
        assertEquals(3, b.getLines().get(0).getCount());
        assertEquals(9_000L, b.getLines().get(0).getLineTotalCentavos());
        assertEquals("cap", b.getLines().get(1).getRefId());
        assertEquals(3, b.getLines().get(1).getCount());
        assertEquals(10_500L, b.getTotalCentavos());
    }

    @Test
    public void names_areSnapshotted() {
        PriceBreakdown b = price(List.of(CartLine.refill("round5", "purified", 1), CartLine.addon("cap", 1)),
                Fulfilment.PICKUP, 0);
        assertEquals("Round 5-gal · Purified", b.getLines().get(0).getName());
        assertEquals("Cap", b.getLines().get(1).getName());
        assertEquals(LineKind.REFILL, b.getLines().get(0).getKind());
        assertEquals(LineKind.ADDON, b.getLines().get(1).getKind());

        Catalog renamed = Catalog.of(
                SeedCatalog.replace(SeedCatalog.sizes(), s -> s.getId().equals("round5"),
                        ContainerSize.of("round5", "Big", "Big", SeedCatalog.sizes().get(0).getLiters(), "x", 0, true)),
                SeedCatalog.types(), SeedCatalog.prices(), SeedCatalog.addons());
        assertEquals("Round 5-gal · Purified", b.getLines().get(0).getName());
        assertEquals("Big · Purified", calculator.price(renamed, fees,
                List.of(CartLine.refill("round5", "purified", 1)), Fulfilment.PICKUP, 0)
                .getLines().get(0).getName());
    }

    @Test
    public void lines_areUnmodifiable() {
        PriceBreakdown b = price(List.of(CartLine.refill("round5", "purified", 1)), Fulfilment.PICKUP, 0);
        assertThrows(UnsupportedOperationException.class, () -> b.getLines().clear());
    }

    @Test
    public void feesFromSettings_matchSettings() {
        Fees f = Fees.from(StationSettings.defaults());
        assertEquals(1_000L, f.getDeliveryPerContainerCentavos());
        assertEquals(1_000L, f.getFetchPerContainerCentavos());
        assertEquals(15_000L, f.getDepositPerGallonCentavos());
        assertThrows(IllegalArgumentException.class, () -> Fees.of(-1L, 0L, 0L));
    }

    @Test
    public void cartLine_validatesCountAndEquality() {
        assertThrows(IllegalArgumentException.class, () -> CartLine.refill("round5", "purified", 0));
        assertThrows(IllegalArgumentException.class, () -> CartLine.addon("cap", 0));
        assertEquals(CartLine.addon("cap", 2), CartLine.addon("cap", 2));
        assertEquals(CartLine.addon("cap", 2).hashCode(), CartLine.addon("cap", 2).hashCode());
        assertEquals("round5_purified", CartLine.refill("round5", "purified", 1).getRefId());
    }
}
