package com.h2ok.prannsss.app.ui.owner.inventory;

import static org.junit.Assert.assertEquals;

import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;

import org.junit.Test;

public class QuantityFormatTest {

    @Test
    public void formatsPiecesWithUnit() {
        assertEquals("97 pcs", QuantityFormat.withUnit(Quantity.ofUnits(97), QuantityUnit.PIECES));
    }

    @Test
    public void groupsThousandsAndKeepsDecimals() {
        assertEquals("1,250.5 L", QuantityFormat.withUnit(Quantity.parse("1250.5"), QuantityUnit.LITERS));
        assertEquals("18.9", QuantityFormat.plain(Quantity.parse("18.9")));
        assertEquals("0.25", QuantityFormat.plain(Quantity.parse("0.25")));
    }

    @Test
    public void signedAmountsUseExplicitSigns() {
        assertEquals("+100", QuantityFormat.signed(Quantity.ofUnits(100)));
        assertEquals("−3", QuantityFormat.signed(Quantity.ofUnits(-3)));
        assertEquals("−1,000.5", QuantityFormat.signed(Quantity.parse("-1000.5")));
    }

    @Test
    public void negativeOnHandUsesATrueMinus() {
        assertEquals("−5 pcs", QuantityFormat.withUnit(Quantity.ofUnits(-5), QuantityUnit.PIECES));
    }

    @Test
    public void zeroHasNoSign() {
        assertEquals("0", QuantityFormat.plain(Quantity.ZERO));
    }
}
