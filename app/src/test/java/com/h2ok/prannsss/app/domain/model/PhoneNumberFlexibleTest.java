package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Tests for the Stage 7 additions to {@link PhoneNumber}: flexible parsing, national digits, display. */
public class PhoneNumberFlexibleTest {

    private static void assertE164(String input) {
        PhoneNumber number = PhoneNumber.parseFlexible(input);
        assertNotNull("should parse: " + input, number);
        assertEquals("+639123456789", number.e164());
    }

    @Test
    public void acceptsTheFourForms() {
        assertE164("09123456789");
        assertE164("9123456789");
        assertE164("639123456789");
        assertE164("+639123456789");
    }

    @Test
    public void acceptsSpacesAndDashes() {
        assertE164("0912 345 6789");
        assertE164("912-345-6789");
        assertE164("+63 912 345 6789");
        assertE164(" 63-912-345-6789 ");
        assertE164("+63  912  345  6789");
    }

    @Test
    public void rejectsWhatIsNotAMobileNumber() {
        assertNull(PhoneNumber.parseFlexible(null));
        assertNull(PhoneNumber.parseFlexible(""));
        assertNull(PhoneNumber.parseFlexible("   "));
        assertNull(PhoneNumber.parseFlexible("912345678"));
        assertNull(PhoneNumber.parseFlexible("81234567890"));
        assertNull(PhoneNumber.parseFlexible("8123456789"));
        assertNull(PhoneNumber.parseFlexible("+449123456789"));
        assertNull(PhoneNumber.parseFlexible("abc"));
        assertNull(PhoneNumber.parseFlexible("09123456789012"));
    }

    @Test
    public void displayShowsPlusSixtyThreeWithGroups() {
        assertEquals("+63 912 345 6789", PhoneNumber.parse("09123456789").display());
        assertEquals("+63 912 345 6789", PhoneNumber.parse("+639123456789").toString());
    }

    @Test
    public void nationalDigitsHaveNoCountryCodeOrZero() {
        assertEquals("9123456789", PhoneNumber.parse("0912 345 6789").nationalDigits());
    }

    @Test
    public void flexibleResultEqualsParsedResult() {
        assertEquals(PhoneNumber.parse("0912 345 6789"), PhoneNumber.parseFlexible("+63 912-345-6789"));
    }
}
