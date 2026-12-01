package com.h2ok.prannsss.app.domain.text;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Cleans text typed by people before it is validated or saved (plan decision D9). Every saved
 * text field (names, addresses, landmarks, notes, reasons) goes through one of these methods.
 */
public final class TextNormalizer {

    /*
     * No regular expressions here on purpose: Android's regex engine (ICU) rejects some Java
     * flags (for example the Unicode character-class flag), which only fail on a phone, never in
     * JVM unit tests. AndroidRegexGuardTest keeps them out of the app.
     */
    private static final char SPACE = ' ';

    private TextNormalizer() {
    }

    /**
     * Cleans single-line text: removes spaces at both ends and turns every run of whitespace
     * (spaces, tabs, line breaks) into one space.
     *
     * @param text the typed text, required
     * @return the cleaned text, empty when the input is blank
     */
    @NonNull
    public static String singleLine(@NonNull String text) {
        Objects.requireNonNull(text, "text");
        StringBuilder out = new StringBuilder(text.length());
        boolean pendingSpace = false;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (isWhitespace(cp)) {
                pendingSpace = out.length() > 0;
            } else {
                if (pendingSpace) {
                    out.append(SPACE);
                    pendingSpace = false;
                }
                out.appendCodePoint(cp);
            }
        }
        return out.toString();
    }

    /**
     * Cleans multi-line text: every line is cleaned like {@link #singleLine(String)}, line breaks
     * are kept (as {@code \n}), and blank lines at the start and end are dropped.
     *
     * @param text the typed text, required
     * @return the cleaned text, empty when the input is blank
     */
    @NonNull
    public static String multiLine(@NonNull String text) {
        Objects.requireNonNull(text, "text");
        List<String> lines = new ArrayList<>();
        for (String line : splitLines(text)) {
            lines.add(singleLine(line));
        }
        int start = 0;
        int end = lines.size();
        while (start < end && lines.get(start).isEmpty()) {
            start++;
        }
        while (end > start && lines.get(end - 1).isEmpty()) {
            end--;
        }
        return String.join("\n", lines.subList(start, end));
    }

    /** Unicode whitespace, including the no-break spaces that Character.isWhitespace skips. */
    private static boolean isWhitespace(int cp) {
        return Character.isWhitespace(cp) || Character.isSpaceChar(cp);
    }

    /** Splits on \r\n, \r, \n, NEL, and the Unicode line and paragraph separators. */
    private static List<String> splitLines(String text) {
        List<String> lines = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r' || c == '\n' || c == '\u0085' || c == '\u2028' || c == '\u2029') {
                lines.add(text.substring(start, i));
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                start = i + 1;
            }
        }
        lines.add(text.substring(start));
        return lines;
    }
}
