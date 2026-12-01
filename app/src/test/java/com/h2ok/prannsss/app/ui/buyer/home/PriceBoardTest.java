package com.h2ok.prannsss.app.ui.buyer.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;

import org.junit.Test;

import java.util.List;

public class PriceBoardTest {

    @Test
    public void listsOfferedSizesWithTheirWaterTypesAndPrices() {
        PriceBoard board = PriceBoard.from(SeedCatalog.catalog());

        assertEquals(4, board.getSizes().size());
        PriceBoard.SizeRow round = board.getSizes().get(0);
        assertEquals("Round 5-gal", round.getSizeName());
        assertEquals(3, round.getPrices().size());
        assertEquals("Purified", round.getPrices().get(0).getTypeName());
        assertEquals(3_000L, round.getPrices().get(0).getPriceCentavos());
        assertEquals(3_500L, round.getPrices().get(1).getPriceCentavos());
        assertEquals(4_000L, round.getPrices().get(2).getPriceCentavos());
    }

    @Test
    public void jugsAreOnlyOfferedInTheirOwnWaterType() {
        PriceBoard board = PriceBoard.from(SeedCatalog.catalog());

        PriceBoard.SizeRow jug = board.getSizes().get(2);
        assertEquals("4 L jug", jug.getSizeName());
        assertEquals(1, jug.getPrices().size());
        assertEquals(1_000L, jug.getPrices().get(0).getPriceCentavos());
    }

    @Test
    public void listsAddonsWithPrices() {
        PriceBoard board = PriceBoard.from(SeedCatalog.catalog());

        assertEquals(2, board.getAddons().size());
        assertEquals("Cap", board.getAddons().get(0).getName());
        assertEquals(500L, board.getAddons().get(0).getPriceCentavos());
        assertEquals(20_000L, board.getAddons().get(1).getPriceCentavos());
    }

    @Test
    public void leavesOutWhatIsTurnedOff() {
        List<ContainerSize> sizes = SeedCatalog.replace(SeedCatalog.sizes(),
                s -> s.getId().equals(SeedCatalog.SLIM5), SeedCatalog.sizes().get(1).withActive(false));
        List<WaterType> types = SeedCatalog.replace(SeedCatalog.types(),
                t -> t.getId().equals(SeedCatalog.ALKALINE), SeedCatalog.types().get(2).withActive(false));
        RefillPrice mineralOff = SeedCatalog.price(SeedCatalog.ROUND5, SeedCatalog.MINERAL).withActive(false);
        List<RefillPrice> prices = SeedCatalog.replace(SeedCatalog.prices(),
                p -> p.getId().equals(mineralOff.getId()), mineralOff);

        PriceBoard board = PriceBoard.from(Catalog.of(sizes, types, prices, SeedCatalog.addons()));

        assertEquals(3, board.getSizes().size());
        PriceBoard.SizeRow round = board.getSizes().get(0);
        assertEquals(1, round.getPrices().size());
        assertEquals("Purified", round.getPrices().get(0).getTypeName());
    }

    @Test
    public void emptyCatalogGivesAnEmptyBoard() {
        assertTrue(PriceBoard.from(Catalog.of(List.of(), List.of(), List.of(), List.of())).isEmpty());
    }
}
