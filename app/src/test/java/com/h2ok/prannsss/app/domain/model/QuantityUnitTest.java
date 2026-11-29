package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class QuantityUnitTest {

    @Test
    public void symbolsAreShortLabels() {
        assertEquals("L", QuantityUnit.LITERS.getSymbol());
        assertEquals("pcs", QuantityUnit.PIECES.getSymbol());
    }
}
