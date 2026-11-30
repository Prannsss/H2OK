package com.h2ok.prannsss.app.domain.order;

import static com.h2ok.prannsss.app.domain.order.AppOrderFixtures.NOW;
import static com.h2ok.prannsss.app.domain.order.AppOrderFixtures.TODAY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.StationSettings;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public class SlotRulesTest {

    private final StationSettings settings = StationSettings.defaults();

    private static DeliverySlot slot(int fromHour, int toHour) {
        return DeliverySlot.of(LocalTime.of(fromHour, 0), LocalTime.of(toHour, 0));
    }

    private SlotRules.Availability check(LocalDate date, DeliverySlot slot, Instant now) {
        return SlotRules.availability(settings, SlotOption.of(date, slot), now);
    }

    @Test
    public void todayOffersOnlySlotsStartingAfterTheLeadTime() {
        // Monday 09:00: the 08-10 slot began already; 10-12, 13-15 and 15-17 are left.
        List<SlotOption> offered = SlotRules.offeredSlots(settings, TODAY, NOW);
        assertEquals(List.of(slot(10, 12), slot(13, 15), slot(15, 17)),
                offered.stream().map(SlotOption::getSlot).collect(java.util.stream.Collectors.toList()));
    }

    @Test
    public void aSlotStartingInsideTheLeadTimeIsTooSoon() {
        Instant nineforty = Instant.parse("2026-11-30T01:40:00Z");
        assertEquals(SlotRules.Availability.TOO_SOON, check(TODAY, slot(10, 12), nineforty));
        Instant nineThirty = Instant.parse("2026-11-30T01:30:00Z");
        assertEquals(SlotRules.Availability.AVAILABLE, check(TODAY, slot(10, 12), nineThirty));
    }

    @Test
    public void aSlotThatAlreadyStartedIsRefused() {
        assertEquals(SlotRules.Availability.TOO_SOON, check(TODAY, slot(8, 10), NOW));
    }

    @Test
    public void aPastDateIsRefused() {
        assertEquals(SlotRules.Availability.DATE_IN_PAST, check(TODAY.minusDays(1), slot(10, 12), NOW));
    }

    @Test
    public void sevenDaysFromTodayAreBookableAndTheEighthIsNot() {
        assertEquals(7, SlotRules.bookableDates(NOW).size());
        assertEquals(TODAY.plusDays(6), SlotRules.bookableDates(NOW).get(6));
        // Dec 6 is a Sunday (closed), so test the range rule with the day after it and a weekday check.
        assertEquals(SlotRules.Availability.BEYOND_RANGE, check(TODAY.plusDays(7), slot(10, 12), NOW));
        assertEquals(SlotRules.Availability.AVAILABLE, check(TODAY.plusDays(1), slot(10, 12), NOW));
    }

    @Test
    public void aSlotOutsideOpeningHoursIsRefused() {
        StationSettings late = settings.toBuilder().slots(List.of(slot(7, 9), slot(16, 18))).build();
        assertEquals(SlotRules.Availability.OUTSIDE_HOURS,
                SlotRules.availability(late, SlotOption.of(TODAY.plusDays(1), slot(7, 9)), NOW));
        assertEquals(SlotRules.Availability.OUTSIDE_HOURS,
                SlotRules.availability(late, SlotOption.of(TODAY.plusDays(1), slot(16, 18)), NOW));
    }

    @Test
    public void aSlotOverlappingTheBreakIsRefused() {
        StationSettings lunch = settings.toBuilder().slots(List.of(slot(11, 13))).build();
        assertEquals(SlotRules.Availability.OUTSIDE_HOURS,
                SlotRules.availability(lunch, SlotOption.of(TODAY.plusDays(1), slot(11, 13)), NOW));
    }

    @Test
    public void aSlotThatIsNotOneOfTheStationSlotsIsRefused() {
        assertEquals(SlotRules.Availability.NOT_A_STATION_SLOT, check(TODAY.plusDays(1), slot(9, 11), NOW));
    }

    @Test
    public void sameDayIsRefusedWhileTheStationIsClosed() {
        Instant sixAm = Instant.parse("2026-11-29T22:00:00Z"); // Monday 06:00 Manila, before opening
        assertEquals(SlotRules.Availability.STATION_CLOSED_NOW, check(TODAY, slot(10, 12), sixAm));
        assertTrue(SlotRules.offeredSlots(settings, TODAY, sixAm).isEmpty());
        // The same slot is fine tomorrow.
        assertEquals(SlotRules.Availability.AVAILABLE, check(TODAY.plusDays(1), slot(10, 12), sixAm));
    }

    @Test
    public void sameDayIsRefusedDuringTheBreak() {
        Instant noon = Instant.parse("2026-11-30T04:15:00Z"); // 12:15 Manila, lunch break
        assertEquals(SlotRules.Availability.STATION_CLOSED_NOW, check(TODAY, slot(15, 17), noon));
    }

    @Test
    public void sameDayIsRefusedWhenTheOwnerClosedTheStationToday() {
        StationSettings closed = settings.toBuilder().openOverride(StationSettings.OpenOverride.CLOSED_TODAY)
                .overrideDate(TODAY).build();
        assertEquals(SlotRules.Availability.STATION_CLOSED_THAT_DAY,
                SlotRules.availability(closed, SlotOption.of(TODAY, slot(10, 12)), NOW));
        assertEquals(SlotRules.Availability.AVAILABLE,
                SlotRules.availability(closed, SlotOption.of(TODAY.plusDays(1), slot(10, 12)), NOW));
    }

    @Test
    public void closedWeekendDaysHaveNoSlotsAndAreLeftOutOfTheDatePicker() {
        LocalDate saturday = TODAY.plusDays(5);
        assertEquals(SlotRules.Availability.STATION_CLOSED_THAT_DAY, check(saturday, slot(10, 12), NOW));
        assertTrue(SlotRules.offeredSlots(settings, saturday, NOW).isEmpty());
        List<LocalDate> dates = SlotRules.datesWithSlots(settings, NOW);
        assertEquals(5, dates.size());
        assertEquals(TODAY, dates.get(0));
    }

    @Test
    public void slotTimesAreStationTime() {
        SlotOption option = SlotOption.of(TODAY, slot(10, 12));
        assertEquals(Instant.parse("2026-11-30T02:00:00Z"), option.getStart());
        assertEquals(Instant.parse("2026-11-30T04:00:00Z"), option.getEnd());
    }

    @Test
    public void normalizeSortsAndRejectsOverlaps() {
        assertEquals(List.of(slot(8, 10), slot(13, 15)), SlotRules.normalize(List.of(slot(13, 15), slot(8, 10))));
        assertThrows(IllegalArgumentException.class, () -> SlotRules.normalize(List.of(slot(8, 11), slot(10, 12))));
    }
}
