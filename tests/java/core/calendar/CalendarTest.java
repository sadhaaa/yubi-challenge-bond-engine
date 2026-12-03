package core.calendar;

import core.instrument.BusinessDayConvention;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link BusinessCalendar}, {@link WeekendOnlyCalendar},
 * {@link HolidayCalendar}, and {@link CalendarRegistry}.
 */
class CalendarTest {

    @Test
    void weekendOnlyIdentifiesWeekendsAndAdjustsDates() {
        BusinessCalendar cal = WeekendOnlyCalendar.INSTANCE;
        // 2026-10-31 is Saturday
        LocalDate saturday = LocalDate.of(2026, 10, 31);
        LocalDate sunday = LocalDate.of(2026, 11, 1);
        LocalDate monday = LocalDate.of(2026, 11, 2);
        LocalDate friday = LocalDate.of(2026, 10, 30);

        assertFalse(cal.isBusinessDay(saturday));
        assertFalse(cal.isBusinessDay(sunday));
        assertTrue(cal.isBusinessDay(friday));
        assertTrue(cal.isBusinessDay(monday));

        assertEquals(saturday, cal.adjust(saturday, BusinessDayConvention.UNADJUSTED));
        assertEquals(monday, cal.adjust(saturday, BusinessDayConvention.FOLLOWING));
        assertEquals(friday, cal.adjust(saturday, BusinessDayConvention.PRECEDING));
        // Modified Following avoids crossing month boundary from Oct 31 to Nov 2
        assertEquals(friday, cal.adjust(saturday, BusinessDayConvention.MODIFIED_FOLLOWING));

        // 2026-01-17 is Saturday mid-month -> Modified Following moves to Monday 2026-01-19
        LocalDate midSat = LocalDate.of(2026, 1, 17);
        assertEquals(LocalDate.of(2026, 1, 19),
                cal.adjust(midSat, BusinessDayConvention.MODIFIED_FOLLOWING));
    }

    @Test
    void loadsIllustrativeHolidaysFromDataDirectory() {
        BusinessCalendar cal = CalendarRegistry.resolve("SAMPLE_HOLIDAYS");

        // 2026-07-15 is Wednesday in data/sample_holidays.csv
        LocalDate sampleHoliday = LocalDate.of(2026, 7, 15);
        assertTrue(cal.isHoliday(sampleHoliday));
        assertEquals(LocalDate.of(2026, 7, 16),
                cal.adjust(sampleHoliday, BusinessDayConvention.FOLLOWING));
        assertEquals(LocalDate.of(2026, 7, 14),
                cal.adjust(sampleHoliday, BusinessDayConvention.PRECEDING));

        // 2028-02-29 is leap-day Tuesday in data/sample_holidays.csv
        LocalDate leapHoliday = LocalDate.of(2028, 2, 29);
        assertTrue(cal.isHoliday(leapHoliday));
        assertEquals(LocalDate.of(2028, 3, 1),
                cal.adjust(leapHoliday, BusinessDayConvention.FOLLOWING));
        assertEquals(LocalDate.of(2028, 2, 28),
                cal.adjust(leapHoliday, BusinessDayConvention.MODIFIED_FOLLOWING));
    }

    @Test
    void throwsCalendarDataExceptionOnMissingOrMalformedHolidayFile(@TempDir Path tempDir) throws IOException {
        assertThrows(CalendarDataException.class,
                () -> HolidayCalendar.fromFile("MISSING", tempDir.resolve("does_not_exist.csv")));

        Path badFile = tempDir.resolve("bad_holidays.csv");
        Files.writeString(badFile, "# comment\nnot-a-date\n");
        assertThrows(CalendarDataException.class,
                () -> HolidayCalendar.fromFile("BAD", badFile));
    }
}
