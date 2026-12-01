package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.text.TextNormalizer;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Checks what the owner typed for a manual expense and builds the {@link Expense}. The note is
 * cleaned with {@link TextNormalizer#multiLine} first. Utility class.
 */
public final class ExpenseDraftValidator {

    /** The largest amount: 999,999,999.99 pesos, in centavos. */
    public static final long MAX_AMOUNT_CENTAVOS = 99_999_999_999L;

    /** A rule a typed expense can break. */
    public enum Problem {
        /** The amount is zero or negative. */
        AMOUNT_NOT_POSITIVE,
        /** The amount is above {@link #MAX_AMOUNT_CENTAVOS}. */
        AMOUNT_TOO_LARGE,
        /** The category OTHER needs a note. */
        NOTE_REQUIRED,
        /** The note is longer than {@link Expense#MAX_NOTE_LENGTH} characters. */
        NOTE_TOO_LONG,
        /** Stock purchases are added automatically; the owner cannot pick them. */
        CATEGORY_NOT_ALLOWED,
        /** The date is after today (Manila). */
        DATE_IN_FUTURE
    }

    private ExpenseDraftValidator() {
    }

    /**
     * Cleans a typed note.
     *
     * @param note the typed text, may be null
     * @return the cleaned text, empty when blank or null
     */
    @NonNull
    public static String normalizeNote(@Nullable String note) {
        return note == null ? "" : TextNormalizer.multiLine(note);
    }

    /**
     * Lists the rules a typed expense breaks.
     *
     * @param date the day, required
     * @param category the category, required
     * @param amountCentavos the amount
     * @param note the typed note, may be null (it is cleaned before it is checked)
     * @param today today in Manila, required
     * @return the problems, empty when valid
     */
    @NonNull
    public static List<Problem> validate(@NonNull LocalDate date, @NonNull ExpenseCategory category,
            long amountCentavos, @Nullable String note, @NonNull LocalDate today) {
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(today, "today");
        List<Problem> problems = new ArrayList<>();
        if (amountCentavos <= 0) {
            problems.add(Problem.AMOUNT_NOT_POSITIVE);
        } else if (amountCentavos > MAX_AMOUNT_CENTAVOS) {
            problems.add(Problem.AMOUNT_TOO_LARGE);
        }
        String clean = normalizeNote(note);
        if (category.requiresNote() && clean.isEmpty()) {
            problems.add(Problem.NOTE_REQUIRED);
        }
        if (clean.length() > Expense.MAX_NOTE_LENGTH) {
            problems.add(Problem.NOTE_TOO_LONG);
        }
        if (!category.isManual()) {
            problems.add(Problem.CATEGORY_NOT_ALLOWED);
        }
        if (date.isAfter(today)) {
            problems.add(Problem.DATE_IN_FUTURE);
        }
        return List.copyOf(problems);
    }

    /**
     * Validates and builds an expense for saving.
     *
     * @param id the id; {@link Expense#NEW_ID} for a new one
     * @param date the day, required
     * @param category the category, required
     * @param amountCentavos the amount
     * @param note the typed note, may be null
     * @param createdAt when it was first saved (the current time for a new one), required
     * @param clock supplies "now" for {@code updatedAt} and today in Manila, required
     * @return the expense with the cleaned note
     * @throws ExpenseDraftException if any rule is broken
     */
    @NonNull
    public static Expense build(@NonNull String id, @NonNull LocalDate date, @NonNull ExpenseCategory category,
            long amountCentavos, @Nullable String note, @NonNull Instant createdAt, @NonNull Clock clock) {
        Objects.requireNonNull(clock, "clock");
        LocalDate today = clock.instant().atZone(ReportRange.ZONE).toLocalDate();
        List<Problem> problems = validate(date, category, amountCentavos, note, today);
        if (!problems.isEmpty()) {
            throw new ExpenseDraftException(problems);
        }
        return new Expense.Builder().id(id).date(date).category(category).amountCentavos(amountCentavos)
                .note(normalizeNote(note)).createdAt(createdAt).updatedAt(clock.instant()).build();
    }
}
