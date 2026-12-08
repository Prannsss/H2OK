package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.Nullable;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A Philippine mobile number. Accepts the common local and international formats and
 * stores the national part (10 digits starting with 9). Immutable.
 */
public final class PhoneNumber {

    private static final String COUNTRY_CODE = "63";
    private static final int NATIONAL_LENGTH = 10;
    private static final Pattern MOBILE_NATIONAL = Pattern.compile("9[0-9]{9}");
    private static final String SEPARATORS = "-().";

    private final String national;

    private PhoneNumber(String national) {
        this.national = national;
    }

    /**
     * Parses a Philippine mobile number.
     *
     * @param input text such as {@code 0917 123 4567}, {@code +63 917 123 4567} or {@code 9171234567}
     * @return the parsed number
     * @throws NullPointerException if {@code input} is null
     * @throws InvalidPhoneNumberException if the input is not a Philippine mobile number
     */
    public static PhoneNumber parse(String input) {
        Objects.requireNonNull(input, "input");
        String national = toNational(input.trim());
        if (national == null) {
            throw new InvalidPhoneNumberException(input);
        }
        return new PhoneNumber(national);
    }

    /**
     * Tells whether the text is a valid Philippine mobile number.
     *
     * @param input text to check, may be null
     * @return true if {@link #parse(String)} would accept it
     */
    public static boolean isValid(String input) {
        if (input == null) {
            return false;
        }
        return toNational(input.trim()) != null;
    }

    /** Drops spaces, dashes, dots and brackets (a loop, not a regex: Android's regex engine differs from the JVM's). */
    private static String withoutSeparators(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!Character.isWhitespace(c) && SEPARATORS.indexOf(c) < 0) {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static String toNational(String text) {
        if (text.isEmpty()) {
            return null;
        }
        boolean plus = text.startsWith("+");
        String body = plus ? text.substring(1) : text;
        String digits = withoutSeparators(body);
        if (plus) {
            if (!digits.startsWith(COUNTRY_CODE)) {
                return null;
            }
            digits = digits.substring(COUNTRY_CODE.length());
        } else if (digits.startsWith(COUNTRY_CODE) && digits.length() == NATIONAL_LENGTH + COUNTRY_CODE.length()) {
            digits = digits.substring(COUNTRY_CODE.length());
        } else if (digits.startsWith("0") && digits.length() == NATIONAL_LENGTH + 1) {
            digits = digits.substring(1);
        }
        if (digits.length() != NATIONAL_LENGTH || !MOBILE_NATIONAL.matcher(digits).matches()) {
            return null;
        }
        return digits;
    }

    /**
     * Returns the number in E.164 form.
     *
     * @return for example {@code +639171234567}
     */
    public String e164() {
        return "+" + COUNTRY_CODE + national;
    }

    /**
     * Returns the number as shown everywhere in the app (plan decision D10): {@code +63}, then
     * the ten digits in groups of 3, 3 and 4.
     *
     * @return for example {@code +63 917 123 4567}
     */
    public String display() {
        return "+" + COUNTRY_CODE + " " + national.substring(0, 3) + " " + national.substring(3, 6) + " "
                + national.substring(6);
    }

    /**
     * Returns the ten national digits, without the country code or a leading zero.
     *
     * @return for example {@code 9171234567}
     */
    public String nationalDigits() {
        return national;
    }

    /**
     * Parses a number typed or pasted in any common form, or returns null when it is not a
     * Philippine mobile number. Accepts {@code 09XXXXXXXXX}, {@code 9XXXXXXXXX},
     * {@code 639XXXXXXXXX} and {@code +639XXXXXXXXX}, with any spaces or dashes between the digits.
     * Use it for input fields; use {@link #parse(String)} when an invalid number is a programming
     * error.
     *
     * @param input the text, may be null
     * @return the number (E.164 form {@code +639XXXXXXXXX}), or null when the text is not valid
     */
    @Nullable
    public static PhoneNumber parseFlexible(@Nullable String input) {
        if (input == null) {
            return null;
        }
        String national = toNational(input.trim());
        return national == null ? null : new PhoneNumber(national);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PhoneNumber)) {
            return false;
        }
        return national.equals(((PhoneNumber) o).national);
    }

    @Override
    public int hashCode() {
        return national.hashCode();
    }

    @Override
    public String toString() {
        return display();
    }

    /** Thrown when text is not a Philippine mobile number. */
    public static final class InvalidPhoneNumberException extends IllegalArgumentException {

        private static final long serialVersionUID = 1L;

        /**
         * Creates the exception.
         *
         * @param input the rejected text
         */
        public InvalidPhoneNumberException(String input) {
            super("Not a Philippine mobile number: \"" + input + "\"");
        }
    }
}
