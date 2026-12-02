package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Converts {@link Expense} to and from an {@code expenses} document: {@code date} (text
 * yyyy-MM-dd), {@code category} (upper-case enum name), {@code amount} (centavos), {@code note}
 * (text, or null when there is none), {@code createdAt} and {@code updatedAt} (timestamps). The note
 * key is always written, so a stored document has exactly these six keys.
 */
public final class ExpenseMapper {

    private ExpenseMapper() {
    }

    /**
     * Converts an expense to its stored fields (all six).
     *
     * @param expense the expense
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull Expense expense) {
        Objects.requireNonNull(expense, "expense");
        Map<String, Object> map = editableMap(expense);
        map.put(FirestorePaths.CREATED_AT, FieldCodec.timestamp(expense.getCreatedAt()));
        return map;
    }

    /**
     * Converts an expense to the fields an edit changes: everything except {@code createdAt}, which
     * never changes after the expense was created.
     *
     * @param expense the expense
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> editableMap(@NonNull Expense expense) {
        Objects.requireNonNull(expense, "expense");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.EXPENSE_DATE, expense.getDate().toString());
        map.put(FirestorePaths.EXPENSE_CATEGORY, expense.getCategory().name());
        map.put(FirestorePaths.EXPENSE_AMOUNT, expense.getAmountCentavos());
        map.put(FirestorePaths.NOTE, expense.getNote());
        map.put(FirestorePaths.UPDATED_AT, FieldCodec.timestamp(expense.getUpdatedAt()));
        return map;
    }

    /**
     * Rebuilds an expense.
     *
     * @param id the document id
     * @param data the document data
     * @return the expense
     * @throws IllegalArgumentException if a required field is missing or invalid
     */
    @NonNull
    public static Expense fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        return new Expense.Builder()
                .id(id)
                .date(parseDate(MapReader.requireString(data, FirestorePaths.EXPENSE_DATE)))
                .category(FieldCodec.enumValue(data, FirestorePaths.EXPENSE_CATEGORY,
                        ExpenseCategory.class))
                .amountCentavos(MapReader.number(data, FirestorePaths.EXPENSE_AMOUNT))
                .note(MapReader.optionalString(data, FirestorePaths.NOTE))
                .createdAt(FieldCodec.instant(data, FirestorePaths.CREATED_AT))
                .updatedAt(FieldCodec.instant(data, FirestorePaths.UPDATED_AT))
                .build();
    }

    /**
     * Parses a stored day.
     *
     * @param text yyyy-MM-dd
     * @return the date
     * @throws IllegalArgumentException if the text is not a date
     */
    @NonNull
    static LocalDate parseDate(@NonNull String text) {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date: " + text, e);
        }
    }
}
