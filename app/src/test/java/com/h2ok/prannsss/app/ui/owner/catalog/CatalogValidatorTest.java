package com.h2ok.prannsss.app.ui.owner.catalog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Quantity;

import org.junit.Test;

public class CatalogValidatorTest {

    @Test
    public void nameMustNotBeBlankOrLong() {
        assertNull(CatalogValidator.nameError("Round 5-gal"));
        assertEquals(FieldError.EMPTY, CatalogValidator.nameError("   "));
        assertEquals(FieldError.TOO_LONG, CatalogValidator.nameError("x".repeat(41)));
        assertNull(CatalogValidator.nameError("x".repeat(40)));
    }

    @Test
    public void litersAcceptUpToThreeDecimals() {
        assertNull(CatalogValidator.litersError("18.9"));
        assertNull(CatalogValidator.litersError("4"));
        assertNull(CatalogValidator.litersError("0.001"));
        assertEquals(Quantity.ofMilli(18_900L), CatalogValidator.parseLiters("18.9"));
    }

    @Test
    public void litersRejectBadInput() {
        assertEquals(FieldError.EMPTY, CatalogValidator.litersError(""));
        assertEquals(FieldError.TOO_MANY_DECIMALS, CatalogValidator.litersError("1.2345"));
        assertEquals(FieldError.NOT_POSITIVE, CatalogValidator.litersError("0"));
        assertEquals(FieldError.NOT_POSITIVE, CatalogValidator.litersError("-1"));
        assertEquals(FieldError.INVALID_NUMBER, CatalogValidator.litersError("abc"));
        assertEquals(FieldError.INVALID_NUMBER, CatalogValidator.litersError("1,5"));
    }

    @Test
    public void pricesParseToCentavos() {
        assertNull(CatalogValidator.priceError("200"));
        assertNull(CatalogValidator.priceError("200.50"));
        assertNull(CatalogValidator.priceError("₱50"));
        assertEquals(20_000L, CatalogValidator.parsePriceCentavos("200"));
        assertEquals(20_050L, CatalogValidator.parsePriceCentavos("200.50"));
        assertEquals(20_050L, CatalogValidator.parsePriceCentavos("200.5"));
    }

    @Test
    public void pricesRejectBadInput() {
        assertEquals(FieldError.EMPTY, CatalogValidator.priceError(" "));
        assertEquals(FieldError.INVALID_NUMBER, CatalogValidator.priceError("abc"));
        assertEquals(FieldError.INVALID_NUMBER, CatalogValidator.priceError("-1"));
        assertEquals(FieldError.INVALID_NUMBER, CatalogValidator.priceError("1.234"));
    }

    @Test
    public void recipeQuantityBlankMeansZero() {
        assertNull(CatalogValidator.recipeQuantityError(""));
        assertEquals(Quantity.ZERO, CatalogValidator.parseRecipeQuantity(""));
        assertNull(CatalogValidator.recipeQuantityError("18.9"));
        assertEquals(FieldError.INVALID_NUMBER, CatalogValidator.recipeQuantityError("-2"));
        assertEquals(FieldError.TOO_MANY_DECIMALS, CatalogValidator.recipeQuantityError("1.2345"));
        assertEquals(FieldError.INVALID_NUMBER, CatalogValidator.recipeQuantityError("x"));
    }

    @Test
    public void priceCellIgnoresPriceWhileNotOffered() {
        assertTrue(CatalogValidator.priceCellErrors("", false).isValid());
        assertEquals(FieldError.EMPTY, CatalogValidator.priceCellErrors("", true).getAmount());
    }
}
