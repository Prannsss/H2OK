package com.h2ok.prannsss.app.domain.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;

public class ExpenseTest {

    private static final Instant NOW = Instant.parse("2026-12-01T01:00:00Z");

    private static Expense.Builder valid() {
        return new Expense.Builder().date(LocalDate.of(2026, 12, 1)).category(ExpenseCategory.RENT)
                .amountCentavos(500_000L).createdAt(NOW).updatedAt(NOW);
    }

    @Test
    public void buildsWithADefaultNewId() {
        Expense expense = valid().build();
        assertEquals(Expense.NEW_ID, expense.getId());
        assertEquals("new", Expense.NEW_ID);
        assertEquals(500_000L, expense.getAmountCentavos());
        assertEquals(ExpenseCategory.RENT, expense.getCategory());
        assertNull(expense.getNote());
    }

    @Test
    public void theAmountMustBeAboveZero() {
        assertThrows(IllegalArgumentException.class, () -> valid().amountCentavos(0L).build());
        assertThrows(IllegalArgumentException.class, () -> valid().amountCentavos(-1L).build());
    }

    @Test
    public void theNoteIsTrimmedBlankBecomesNullAndTooLongIsRefused() {
        assertEquals("June bill", valid().note("  June bill ").build().getNote());
        assertNull(valid().note("   ").build().getNote());
        assertEquals(200, valid().note("x".repeat(200)).build().getNote().length());
        assertThrows(IllegalArgumentException.class, () -> valid().note("x".repeat(201)).build());
    }

    @Test
    public void requiredValuesAreChecked() {
        assertThrows(NullPointerException.class, () -> new Expense.Builder().category(ExpenseCategory.RENT)
                .amountCentavos(1L).createdAt(NOW).updatedAt(NOW).build());
        assertThrows(IllegalArgumentException.class, () -> valid().id(" ").build());
    }

    @Test
    public void toBuilderCopiesEverythingAndEqualityFollowsTheValues() {
        Expense expense = valid().id("e1").note("Paid").build();
        Expense copy = expense.toBuilder().build();
        assertEquals(expense, copy);
        assertEquals(expense.hashCode(), copy.hashCode());
        assertNotEquals(expense, expense.toBuilder().amountCentavos(1L).build());
        assertTrue(expense.toString().contains("e1"));
    }

    @Test
    public void onlyStockPurchasesIsAutomaticAndOnlyOtherNeedsANote() {
        for (ExpenseCategory c : ExpenseCategory.values()) {
            assertEquals(c != ExpenseCategory.STOCK_PURCHASES, c.isManual());
            assertEquals(c == ExpenseCategory.OTHER, c.requiresNote());
        }
        assertFalse(ExpenseCategory.STOCK_PURCHASES.isManual());
    }
}
