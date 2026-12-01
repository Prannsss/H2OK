package com.h2ok.prannsss.app.domain.order;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.StationSettings;

import org.junit.Test;

import java.time.LocalTime;

public class SlotHoursCheckTest {

    private static final StationSettings SETTINGS = StationSettings.defaults();

    private static DeliverySlot slot(int fromHour, int toHour) {
        return DeliverySlot.of(LocalTime.of(fromHour, 0), LocalTime.of(toHour, 0));
    }

    @Test
    public void defaultSlotsFitTheDefaultHours() {
        for (DeliverySlot slot : DeliverySlot.defaults()) {
            assertTrue(slot.display(), SlotHoursCheck.fitsSomeOpenDay(SETTINGS, slot));
        }
    }

    @Test
    public void windowAfterClosingFitsNoDay() {
        assertFalse(SlotHoursCheck.fitsSomeOpenDay(SETTINGS, slot(18, 20)));
    }

    @Test
    public void windowBeforeOpeningFitsNoDay() {
        assertFalse(SlotHoursCheck.fitsSomeOpenDay(SETTINGS, slot(6, 8)));
    }

    @Test
    public void windowOverTheBreakFitsNoDay() {
        assertFalse(SlotHoursCheck.fitsSomeOpenDay(SETTINGS, slot(11, 14)));
    }
}
