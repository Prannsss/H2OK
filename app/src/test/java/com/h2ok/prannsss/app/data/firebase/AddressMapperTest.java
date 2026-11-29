package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.h2ok.prannsss.app.domain.model.Address;

import org.junit.Test;

import java.util.Map;

public class AddressMapperTest {

    @Test
    public void roundTrip() {
        Address a = Address.builder().id("a1").line("12 Rizal St").barangay("San Jose")
                .city("Manila").landmark("blue gate").isDefault(true).build();
        Map<String, Object> map = AddressMapper.toMap(a);
        assertEquals(true, map.get("isDefault"));
        assertEquals(a, AddressMapper.fromMap("a1", map));
    }

    @Test
    public void roundTripEmptyLandmarkNotDefault() {
        Address a = Address.builder().id("a2").line("L").barangay("B").city("C").build();
        assertEquals(a, AddressMapper.fromMap("a2", AddressMapper.toMap(a)));
    }

    @Test
    public void blankLineIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> AddressMapper.fromMap("x", Map.of("barangay", "b", "city", "c")));
    }
}
