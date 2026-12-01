package com.h2ok.prannsss.app.domain.text;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Cleans text typed by people before it is validated or saved (plan decision D9). Every saved
 * text field (names, addresses, landmarks, notes, reasons) goes through one of these methods.
 */
public final class TextNormalizer {

    /** Any run of Unicode whitespace, including tabs, line breaks and the no-break space. */
    private static final Pattern WHITESPACE_RUN = Pattern.compile("(?U)\\s+");
    private static final Pattern LINE_BREAK = Pattern.compile("\\R");
    private static final String SPACE = " ";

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
        return WHITESPACE_RUN.matcher(text).replaceAll(SPACE).trim();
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
        for (String line : LINE_BREAK.split(text, -1)) {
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
}
