package core.calendar;

import core.instrument.InvalidBondException;

import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * Stateless {@link BusinessCalendar} treating Saturdays and Sundays as non-business days
 * with no additional market holidays.
 */
public final class WeekendOnlyCalendar implements BusinessCalendar {

    /** Canonical identifier {@code "WEEKEND_ONLY"}. */
    public static final String NAME = "WEEKEND_ONLY";

    /** Shared immutable singleton instance. */
    public static final WeekendOnlyCalendar INSTANCE = new WeekendOnlyCalendar();

    private WeekendOnlyCalendar() {
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean isBusinessDay(LocalDate date) {
        if (date == null) {
            throw new InvalidBondException("date must not be null.");
        }
        DayOfWeek dow = date.getDayOfWeek();
        return dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY;
    }
}
