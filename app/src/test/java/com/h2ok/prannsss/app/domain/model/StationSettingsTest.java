package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.Test;

public class StationSettingsTest {

    @Test
    public void defaultsMatchSeedValues() {
        StationSettings s = StationSettings.defaults();
        assertEquals("H2OK", s.getName());
        assertEquals("+639953952134", s.getPhone().e164());
        assertEquals("+63 995 395 2134", s.getPhone().display());
        assertEquals(StationSettings.OpenOverride.NONE, s.getOpenOverride());
        assertEquals(null, s.getOverrideDate());
        assertEquals(WeeklyHours.defaults(), s.getHours());
        assertEquals(DeliverySlot.defaults(), s.getSlots());
        assertEquals(1_000L, s.getDeliveryFeeCentavos());
        assertEquals(1_000L, s.getFetchFeeCentavos());
        assertEquals(15_000L, s.getDepositCentavos());
        assertEquals(50_000L, s.getDefaultCreditLimitCentavos());
        assertEquals(LocalTime.of(19, 0), s.getReminderTime());
    }

    @Test
    public void defaultSlotsAreFourTwoHourWindows() {
        List<DeliverySlot> slots = StationSettings.defaults().getSlots();
        assertEquals(4, slots.size());
        assertEquals("08:00–10:00", slots.get(0).display());
        assertEquals("15:00–17:00", slots.get(3).display());
    }

    @Test
    public void builderChangesFieldsAndKeepsRest() {
        StationSettings changed = StationSettings.defaults().toBuilder()
                .name("H2OK Mabolo")
                .deliveryFeeCentavos(2_000L)
                .build();
        assertEquals("H2OK Mabolo", changed.getName());
        assertEquals(2_000L, changed.getDeliveryFeeCentavos());
        assertEquals(StationSettings.defaults().getDepositCentavos(), changed.getDepositCentavos());
    }

    @Test
    public void closedTodayNeedsADate() {
        try {
            StationSettings.defaults().toBuilder()
                    .openOverride(StationSettings.OpenOverride.CLOSED_TODAY)
                    .build();
            throw new AssertionError("CLOSED_TODAY without a date must be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        StationSettings closed = StationSettings.defaults().toBuilder()
                .openOverride(StationSettings.OpenOverride.CLOSED_TODAY)
                .overrideDate(LocalDate.of(2026, 12, 1))
                .build();
        assertEquals(LocalDate.of(2026, 12, 1), closed.getOverrideDate());
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeMoneyIsRejected() {
        StationSettings.defaults().toBuilder().depositCentavos(-1L).build();
    }

    @Test(expected = IllegalArgumentException.class)
    public void blankNameIsRejected() {
        StationSettings.defaults().toBuilder().name("  ").build();
    }

    @Test
    public void slotsAreUnmodifiable() {
        StationSettings s = StationSettings.defaults();
        try {
            s.getSlots().clear();
            throw new AssertionError("slots must be unmodifiable");
        } catch (UnsupportedOperationException expected) {
            assertTrue(s.getSlots().size() == 4);
        }
        assertFalse(s.getSlots().isEmpty());
    }
}
