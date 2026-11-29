package com.h2ok.prannsss.app.domain.model;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A Philippine mobile number. Accepts the common local and international formats and
 * stores the national part (10 digits starting with 9). Immutable.
 */
public final class PhoneNumber {

    private static final String COUNTRY_CODE = "63";
    private static final int NATIONAL_LENGTH = 10;
    private static final Pattern MOBILE_NATIONAL = Pattern.compile("9\\d{9}");
    private static final Pattern SEPARATORS = Pattern.compile("[\\s\\-().]");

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

    private static String toNational(String text) {
        if (text.isEmpty()) {
            return null;
        }
        boolean plus = text.startsWith("+");
        String body = plus ? text.substring(1) : text;
        String digits = SEPARATORS.matcher(body).replaceAll("");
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
     * Returns the number in the local display form.
     *
     * @return for example {@code 0917 123 4567}
     */
    public String display() {
        return "0" + national.substring(0, 3) + " " + national.substring(3, 6) + " " + national.substring(6);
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
