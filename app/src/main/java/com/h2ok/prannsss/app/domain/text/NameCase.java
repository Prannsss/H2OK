package com.h2ok.prannsss.app.domain.text;

import androidx.annotation.NonNull;

import java.util.Locale;
import java.util.Objects;

/**
 * Title Case for person names (plan decision D9): {@code "  maria   dela  cruz "} becomes
 * {@code "Maria Dela Cruz"}.
 */
public final class NameCase {

    private NameCase() {
    }

    /**
     * Cleans the spacing with {@link TextNormalizer#singleLine(String)}, then capitalises every
     * word and lower-cases the rest. Hyphens and apostrophes start a new part, so
     * {@code "dela cruz-santos"} gives {@code "Dela Cruz-Santos"} and {@code "o'neil"} gives
     * {@code "O'Neil"}. A trailing possessive {@code 's} stays lower case. Works for any letter
     * (for example {@code "PEÑA"} gives {@code "Peña"}).
     *
     * @param name the typed name, required
     * @return the cleaned name in Title Case, empty when the input is blank
     */
    @NonNull
    public static String title(@NonNull String name) {
        String clean = TextNormalizer.singleLine(Objects.requireNonNull(name, "name"));
        StringBuilder out = new StringBuilder(clean.length());
        boolean startOfPart = true;
        int i = 0;
        while (i < clean.length()) {
            int cp = clean.codePointAt(i);
            int len = Character.charCount(cp);
            if (Character.isLetter(cp)) {
                if (startOfPart) {
                    out.appendCodePoint(Character.toTitleCase(cp));
                } else {
                    out.append(new String(Character.toChars(cp)).toLowerCase(Locale.ROOT));
                }
                startOfPart = false;
            } else {
                out.appendCodePoint(cp);
                startOfPart = cp == ' ' || cp == '-' || isApostrophe(cp);
                if (isApostrophe(cp) && isPossessiveS(clean, i + len)) {
                    startOfPart = false;
                }
            }
            i += len;
        }
        return out.toString();
    }

    private static boolean isApostrophe(int cp) {
        return cp == '\'' || cp == '’';
    }

    /** True when the text from {@code from} is exactly "s" or "S" followed by a space or the end. */
    private static boolean isPossessiveS(String text, int from) {
        if (from >= text.length()) {
            return false;
        }
        char c = text.charAt(from);
        boolean isS = c == 's' || c == 'S';
        return isS && (from + 1 == text.length() || text.charAt(from + 1) == ' ');
    }
}
