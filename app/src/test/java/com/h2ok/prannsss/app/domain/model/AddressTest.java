package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AddressTest {

    private static Address.Builder sample() {
        return Address.builder()
                .line("Blk 4 Lot 12")
                .barangay("Mabolo")
                .city("Cebu City")
                .landmark("blue gate by the sari-sari store");
    }

    @Test
    public void buildsWithAllFields() {
        Address address = sample().id("a1").isDefault(true).build();
        assertEquals("a1", address.getId());
        assertEquals("Blk 4 Lot 12", address.getLine());
        assertEquals("Mabolo", address.getBarangay());
        assertEquals("Cebu City", address.getCity());
        assertEquals("blue gate by the sari-sari store", address.getLandmark());
        assertTrue(address.isDefault());
    }

    @Test
    public void idAndLandmarkMayBeAbsentOrEmpty() {
        Address address = Address.builder().line("Lot 1").barangay("Lahug").city("Cebu City").build();
        assertNull(address.getId());
        assertEquals("", address.getLandmark());
        assertFalse(address.isDefault());
    }

    @Test
    public void singleLineJoinsParts() {
        assertEquals("Blk 4 Lot 12, Mabolo, Cebu City", sample().build().singleLine());
    }

    @Test
    public void blankRequiredFieldsAreRejectedWithFieldName() {
        assertRejected(sample().line("   "), "line");
        assertRejected(sample().barangay(""), "barangay");
        assertRejected(sample().city("\t"), "city");
    }

    @Test
    public void valuesAreTrimmed() {
        Address address = sample().line("  Blk 4  ").build();
        assertEquals("Blk 4", address.getLine());
    }

    @Test
    public void toBuilderAndWithDefaultKeepFields() {
        Address original = sample().id("a1").build();
        Address copy = original.toBuilder().city("Lapu-Lapu City").build();
        assertEquals("Lapu-Lapu City", copy.getCity());
        assertEquals("a1", copy.getId());

        Address defaulted = original.withDefault(true);
        assertTrue(defaulted.isDefault());
        assertFalse(original.isDefault());
        assertEquals(original.getLine(), defaulted.getLine());
    }

    @Test
    public void equalityByValue() {
        assertEquals(sample().id("a1").build(), sample().id("a1").build());
        assertFalse(sample().id("a1").build().equals(sample().id("a1").isDefault(true).build()));
    }

    @Test
    public void toStringMentionsDefault() {
        assertTrue(sample().isDefault(true).build().toString().contains("default"));
    }

    private static void assertRejected(Address.Builder builder, String field) {
        try {
            builder.build();
            throw new AssertionError("expected rejection for " + field);
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains(field));
        }
    }
}
