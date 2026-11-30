package com.h2ok.prannsss.app.ui.owner.sales;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.ZoneId;
import java.util.List;

public class SaleItemSummaryTest {

    @Test
    public void joinsQuantitiesAndNames() {
        assertEquals("2× Round 5-gal · Purified, 1× Cap",
                SaleItemSummary.of(SalesFixtures.walkInLines()));
    }

    @Test
    public void emptyListGivesEmptyText() {
        assertEquals("", SaleItemSummary.of(List.of()));
    }

    @Test
    public void timesAreShownInManila() {
        assertEquals("4:05 PM", SalesFormats.time(SalesFixtures.SALE_TIME, SalesFormats.ZONE));
        assertEquals("Nov 30, 2026 · 4:05 PM",
                SalesFormats.dateTime(SalesFixtures.SALE_TIME, SalesFormats.ZONE));
        assertEquals("8:05 AM", SalesFormats.time(SalesFixtures.SALE_TIME, ZoneId.of("UTC")));
    }
}
