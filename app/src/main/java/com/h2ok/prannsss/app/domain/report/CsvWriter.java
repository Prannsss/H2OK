package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Builds a CSV text following RFC 4180 (plan decision D4): rows end with CRLF, a field containing a
 * comma, a double quote, CR or LF is wrapped in double quotes and its quotes are doubled. The text
 * starts with a UTF-8 byte order mark (U+FEFF) so Excel reads it as UTF-8 and shows the peso sign.
 * Not thread safe; use one writer per file.
 */
public final class CsvWriter {

    /** The byte order mark written at the start of the text. */
    public static final char BOM = '\uFEFF';

    private static final String CRLF = "\r\n";
    private static final char QUOTE = '"';
    private static final long CENTAVOS_PER_PESO = 100L;

    private final StringBuilder out = new StringBuilder().append(BOM);

    /**
     * Adds a row.
     *
     * @param fields the fields; null counts as empty
     * @return this writer
     */
    @NonNull
    public CsvWriter row(@NonNull String... fields) {
        return row(Arrays.asList(fields));
    }

    /**
     * Adds a row.
     *
     * @param fields the fields, required; an entry may be null (written empty)
     * @return this writer
     */
    @NonNull
    public CsvWriter row(@NonNull List<String> fields) {
        Objects.requireNonNull(fields, "fields");
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                out.append(',');
            }
            out.append(escape(fields.get(i)));
        }
        out.append(CRLF);
        return this;
    }

    /**
     * Adds an empty row (a blank line).
     *
     * @return this writer
     */
    @NonNull
    public CsvWriter blankRow() {
        out.append(CRLF);
        return this;
    }

    /**
     * Returns the text written so far, starting with the byte order mark.
     *
     * @return the CSV text
     */
    @NonNull
    @Override
    public String toString() {
        return out.toString();
    }

    /**
     * Quotes a field when needed.
     *
     * @param field the field text, may be null
     * @return the text to write
     */
    @NonNull
    public static String escape(String field) {
        if (field == null || field.isEmpty()) {
            return "";
        }
        boolean needsQuotes = false;
        for (int i = 0; i < field.length(); i++) {
            char c = field.charAt(i);
            if (c == ',' || c == QUOTE || c == '\r' || c == '\n') {
                needsQuotes = true;
                break;
            }
        }
        if (!needsQuotes) {
            return field;
        }
        StringBuilder quoted = new StringBuilder(field.length() + 2).append(QUOTE);
        for (int i = 0; i < field.length(); i++) {
            char c = field.charAt(i);
            if (c == QUOTE) {
                quoted.append(QUOTE);
            }
            quoted.append(c);
        }
        return quoted.append(QUOTE).toString();
    }

    /**
     * Formats centavos as a plain decimal with two places, no peso sign and no thousands
     * separator, so a spreadsheet reads it as a number: 125000 gives {@code 1250.00}.
     *
     * @param centavos the amount, may be negative
     * @return the decimal text
     */
    @NonNull
    public static String amount(long centavos) {
        long abs = Math.abs(centavos);
        long pesos = abs / CENTAVOS_PER_PESO;
        long cents = abs % CENTAVOS_PER_PESO;
        String sign = centavos < 0 ? "-" : "";
        return sign + pesos + "." + (cents < 10 ? "0" : "") + cents;
    }
}
