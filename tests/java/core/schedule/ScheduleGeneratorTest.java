package core.schedule;

import core.calendar.BusinessCalendar;
import core.calendar.CalendarRegistry;
import core.calendar.WeekendOnlyCalendar;
import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.StubConvention;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link ScheduleGenerator} and {@link CouponSchedule}.
 */
class ScheduleGeneratorTest {

    @Test
    void generatesEndOfMonthLeapYearSemiannualSchedule() {
        CouponSchedule schedule = ScheduleGenerator.generate(
                LocalDate.of(2027, 8, 31),
                LocalDate.of(2029, 8, 31),
                CouponFrequency.SEMIANNUAL,
                BusinessDayConvention.UNADJUSTED,
                WeekendOnlyCalendar.INSTANCE,
                true,
                StubConvention.SHORT_FIRST);

        assertEquals(List.of(
                LocalDate.of(2028, 2, 29),
                LocalDate.of(2028, 8, 31),
                LocalDate.of(2029, 2, 28),
                LocalDate.of(2029, 8, 31)), schedule.paymentDates());

        assertThrows(UnsupportedOperationException.class,
                () -> schedule.paymentDates().add(LocalDate.of(2030, 1, 1)));
    }

    @Test
    void generatesShortStubAndLongStubFirstPeriods() {
        LocalDate issue = LocalDate.of(2026, 1, 15);
        LocalDate maturity = LocalDate.of(2027, 6, 15);

        CouponSchedule shortStub = ScheduleGenerator.generate(
                issue, maturity, CouponFrequency.SEMIANNUAL,
                BusinessDayConvention.UNADJUSTED, WeekendOnlyCalendar.INSTANCE,
                false, StubConvention.SHORT_FIRST);

        assertEquals(List.of(
                LocalDate.of(2026, 6, 15),
                LocalDate.of(2026, 12, 15),
                LocalDate.of(2027, 6, 15)), shortStub.paymentDates());

        CouponSchedule longStub = ScheduleGenerator.generate(
                issue, maturity, CouponFrequency.SEMIANNUAL,
                BusinessDayConvention.UNADJUSTED, WeekendOnlyCalendar.INSTANCE,
                false, StubConvention.LONG_FIRST);

        assertEquals(List.of(
                LocalDate.of(2026, 12, 15),
                LocalDate.of(2027, 6, 15)), longStub.paymentDates());
    }

    @Test
    void appliesBusinessDayAdjustmentToCouponDates() {
        BusinessCalendar sampleHolidays = CalendarRegistry.resolve("SAMPLE_HOLIDAYS");
        // 2026-01-15 to 2027-01-15 semiannual: 2026-07-15 is a sample holiday (Wednesday)
        // -> FOLLOWING shifts 2026-07-15 to 2026-07-16
        CouponSchedule adjusted = ScheduleGenerator.generate(
                LocalDate.of(2026, 1, 15),
                LocalDate.of(2027, 1, 15),
                CouponFrequency.SEMIANNUAL,
                BusinessDayConvention.FOLLOWING,
                sampleHolidays,
                false,
                StubConvention.SHORT_FIRST);

        assertEquals(List.of(
                LocalDate.of(2026, 7, 16),
                LocalDate.of(2027, 1, 15)), adjusted.paymentDates());
    }

    @Test
    void adjustsWeekendMaturityUsingFollowingConvention() {
        CouponSchedule schedule = ScheduleGenerator.generate(
                LocalDate.of(2025, 10, 31),
                LocalDate.of(2026, 10, 31),
                CouponFrequency.SEMIANNUAL,
                BusinessDayConvention.FOLLOWING,
                WeekendOnlyCalendar.INSTANCE,
                true,
                StubConvention.SHORT_FIRST);

        assertEquals(LocalDate.of(2026, 11, 2), schedule.paymentDates().getLast());
    }

    @Test
    void adjustsHolidayMaturityUsingFollowingConvention() {
        BusinessCalendar sampleHolidays = CalendarRegistry.resolve("SAMPLE_HOLIDAYS");
        CouponSchedule schedule = ScheduleGenerator.generate(
                LocalDate.of(2026, 1, 15),
                LocalDate.of(2028, 2, 29),
                CouponFrequency.SEMIANNUAL,
                BusinessDayConvention.FOLLOWING,
                sampleHolidays,
                false,
                StubConvention.SHORT_FIRST);

        assertEquals(LocalDate.of(2028, 3, 1), schedule.paymentDates().getLast());
    }

    @Test
    void exposesPreviousNextAndCurrentPeriodRelativeToSettlement() {
        CouponSchedule schedule = ScheduleGenerator.generate(
                LocalDate.of(2026, 1, 15),
                LocalDate.of(2028, 1, 15),
                CouponFrequency.SEMIANNUAL,
                BusinessDayConvention.UNADJUSTED,
                WeekendOnlyCalendar.INSTANCE,
                false,
                StubConvention.SHORT_FIRST);

        // On issue date
        LocalDate issue = LocalDate.of(2026, 1, 15);
        assertEquals(Optional.of(issue), schedule.previousCouponDate(issue));
        assertEquals(Optional.of(LocalDate.of(2026, 7, 15)), schedule.nextCouponDate(issue));

        // Mid-period
        LocalDate mid = LocalDate.of(2026, 10, 10);
        assertEquals(Optional.of(LocalDate.of(2026, 7, 15)), schedule.previousCouponDate(mid));
        assertEquals(Optional.of(LocalDate.of(2027, 1, 15)), schedule.nextCouponDate(mid));
        Optional<CouponPeriod> current = schedule.currentPeriod(mid);
        assertTrue(current.isPresent());
        assertEquals(LocalDate.of(2026, 7, 15), current.get().accrualStartDate());
        assertEquals(LocalDate.of(2027, 1, 15), current.get().accrualEndDate());

        // On coupon date itself
        LocalDate onCoupon = LocalDate.of(2027, 1, 15);
        assertEquals(Optional.of(onCoupon), schedule.previousCouponDate(onCoupon));
        assertEquals(Optional.of(LocalDate.of(2027, 7, 15)), schedule.nextCouponDate(onCoupon));
    }
}
