package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public class PhoneNumberTest {

    private static final String E164 = "+639171234567";
    private static final String DISPLAY = "+63 917 123 4567";

    @Test
    public void acceptsEveryMobileFormat() {
        String[] inputs = {
            "09171234567",
            "0917 123 4567",
            "0917-123-4567",
            "+639171234567",
            "+63 917 123 4567",
            "639171234567",
            "9171234567",
            "  0917 123 4567  ",
        };
        for (String input : inputs) {
            PhoneNumber phone = PhoneNumber.parse(input);
            assertEquals("input " + input, E164, phone.e164());
            assertEquals("input " + input, DISPLAY, phone.display());
            assertTrue("input " + input, PhoneNumber.isValid(input));
        }
    }

    @Test
    public void rejectsLandlinesShortLongForeignAndGarbage() {
        String[] inputs = {
            "",
            "   ",
            "028 123 4567",
            "+63 2 1234 5678",
            "0917 123 456",
            "091712345678",
            "+6391712345",
            "+1 917 123 4567",
            "08171234567",
            "0917abc4567",
            "+63 917 123 45X",
        };
        for (String input : inputs) {
            try {
                PhoneNumber.parse(input);
                fail("Should reject: \"" + input + "\"");
            } catch (PhoneNumber.InvalidPhoneNumberException expected) {
                assertFalse(PhoneNumber.isValid(input));
            }
        }
    }

    @Test
    public void isValidFalseForNull() {
        assertFalse(PhoneNumber.isValid(null));
    }

    @Test(expected = NullPointerException.class)
    public void parseRejectsNull() {
        PhoneNumber.parse(null);
    }

    @Test
    public void exceptionIsIllegalArgument() {
        assertTrue(new PhoneNumber.InvalidPhoneNumberException("x") instanceof IllegalArgumentException);
    }

    @Test
    public void equalityIgnoresFormatting() {
        PhoneNumber a = PhoneNumber.parse("0917 123 4567");
        PhoneNumber b = PhoneNumber.parse("+63 917-123-4567");
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, PhoneNumber.parse("0918 123 4567"));
    }

    @Test
    public void toStringIsDisplay() {
        assertEquals(DISPLAY, PhoneNumber.parse("+639171234567").toString());
    }
}
