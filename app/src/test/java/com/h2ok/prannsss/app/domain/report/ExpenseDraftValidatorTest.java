package com.h2ok.prannsss.app.domain.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.report.ExpenseDraftValidator.Problem;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

public class ExpenseDraftValidatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), ZoneOffset.UTC);

    private static List<Problem> check(ExpenseCategory category, long amount, String note, LocalDate date) {
        return ExpenseDraftValidator.validate(date, category, amount, note, TODAY);
    }

    @Test
    public void aGoodExpenseHasNoProblems() {
        assertTrue(check(ExpenseCategory.ELECTRICITY, 123_456L, null, TODAY).isEmpty());
        assertTrue(check(ExpenseCategory.RENT, 1L, "Dec", TODAY.minusDays(40)).isEmpty());
    }

    @Test
    public void amountMustBePositive() {
        assertEquals(List.of(Problem.AMOUNT_NOT_POSITIVE), check(ExpenseCategory.RENT, 0L, null, TODAY));
        assertEquals(List.of(Problem.AMOUNT_NOT_POSITIVE), check(ExpenseCategory.RENT, -5L, null, TODAY));
    }

    @Test
    public void amountMayBeNineHundredNinetyNineMillionAndNoMore() {
        assertTrue(check(ExpenseCategory.RENT, 99_999_999_999L, null, TODAY).isEmpty());
        assertEquals(List.of(Problem.AMOUNT_TOO_LARGE), check(ExpenseCategory.RENT, 100_000_000_000L, null, TODAY));
    }

    @Test
    public void otherNeedsANoteAndABlankOneDoesNotCount() {
        assertEquals(List.of(Problem.NOTE_REQUIRED), check(ExpenseCategory.OTHER, 100L, null, TODAY));
        assertEquals(List.of(Problem.NOTE_REQUIRED), check(ExpenseCategory.OTHER, 100L, "  \n  ", TODAY));
        assertTrue(check(ExpenseCategory.OTHER, 100L, "Bank fee", TODAY).isEmpty());
    }

    @Test
    public void noteLengthIsCheckedAfterCleaningWhitespace() {
        assertTrue(check(ExpenseCategory.RENT, 100L, "x".repeat(200), TODAY).isEmpty());
        assertEquals(List.of(Problem.NOTE_TOO_LONG), check(ExpenseCategory.RENT, 100L, "x".repeat(201), TODAY));
        // Extra spaces collapse, so this is 3 characters long, not 40.
        assertTrue(check(ExpenseCategory.RENT, 100L, "a" + " ".repeat(30) + "b", TODAY).isEmpty());
    }

    @Test
    public void stockPurchasesCannotBePickedByHand() {
        assertEquals(List.of(Problem.CATEGORY_NOT_ALLOWED), check(ExpenseCategory.STOCK_PURCHASES, 100L, null, TODAY));
    }

    @Test
    public void aFutureDateIsRefusedButTodayIsFine() {
        assertEquals(List.of(Problem.DATE_IN_FUTURE), check(ExpenseCategory.RENT, 100L, null, TODAY.plusDays(1)));
        assertTrue(check(ExpenseCategory.RENT, 100L, null, TODAY).isEmpty());
    }

    @Test
    public void severalProblemsAreAllReported() {
        List<Problem> problems = check(ExpenseCategory.OTHER, 0L, null, TODAY.plusDays(2));
        assertEquals(List.of(Problem.AMOUNT_NOT_POSITIVE, Problem.NOTE_REQUIRED, Problem.DATE_IN_FUTURE), problems);
    }

    @Test
    public void normalizeNoteCleansLinesAndSpaces() {
        assertEquals("Line one\nLine two", ExpenseDraftValidator.normalizeNote("\n  Line   one \n Line two  \n\n"));
        assertEquals("", ExpenseDraftValidator.normalizeNote(null));
        assertEquals("", ExpenseDraftValidator.normalizeNote("   "));
    }

    @Test
    public void buildGivesAnExpenseWithTheCleanedNoteAndTheClockTimes() {
        Instant created = Instant.parse("2026-11-01T00:00:00Z");
        Expense expense = ExpenseDraftValidator.build("e1", TODAY, ExpenseCategory.SUPPLIES, 25_000L,
                "  Tissue   rolls ", created, CLOCK);
        assertEquals("e1", expense.getId());
        assertEquals("Tissue rolls", expense.getNote());
        assertEquals(created, expense.getCreatedAt());
        assertEquals(CLOCK.instant(), expense.getUpdatedAt());
    }

    @Test
    public void buildWithoutANoteLeavesItNull() {
        Expense expense = ExpenseDraftValidator.build(Expense.NEW_ID, TODAY, ExpenseCategory.RENT, 100L, "   ",
                CLOCK.instant(), CLOCK);
        assertNull(expense.getNote());
    }

    @Test
    public void buildUsesManilaTodayNotUtcToday() {
        // 17:00 UTC on 1 Dec is already 2 Dec in Manila, so 2 Dec is not in the future.
        Clock lateUtc = Clock.fixed(Instant.parse("2026-12-01T17:00:00Z"), ZoneOffset.UTC);
        Expense expense = ExpenseDraftValidator.build("e2", LocalDate.of(2026, 12, 2), ExpenseCategory.RENT, 100L,
                null, lateUtc.instant(), lateUtc);
        assertEquals(LocalDate.of(2026, 12, 2), expense.getDate());
    }

    @Test
    public void buildThrowsWithTheProblems() {
        ExpenseDraftException e = assertThrows(ExpenseDraftException.class,
                () -> ExpenseDraftValidator.build("e1", TODAY, ExpenseCategory.OTHER, -1L, null, CLOCK.instant(),
                        CLOCK));
        assertEquals(List.of(Problem.AMOUNT_NOT_POSITIVE, Problem.NOTE_REQUIRED), e.getProblems());
    }
}
