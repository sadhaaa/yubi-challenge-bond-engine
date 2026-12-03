package core.calendar;

import core.instrument.BusinessDayConvention;
import core.instrument.InvalidBondException;

import java.time.LocalDate;

/**
 * Business calendar defining business days vs holidays and supporting business-day
 * date adjustments.
 *
 * <p>Adjustment rules:</p>
 * <ul>
 *   <li>{@link BusinessDayConvention#UNADJUSTED}: returns the input date unchanged.</li>
 *   <li>{@link BusinessDayConvention#FOLLOWING}: steps forward 1 day at a time until a business day is reached.</li>
 *   <li>{@link BusinessDayConvention#PRECEDING}: steps backward 1 day at a time until a business day is reached.</li>
 *   <li>{@link BusinessDayConvention#MODIFIED_FOLLOWING}: applies {@code FOLLOWING}, and if the adjusted
 *       date falls in a different month, applies {@code PRECEDING} from the original date instead.</li>
 * </ul>
 */
public interface BusinessCalendar {

    /**
     * Returns the identifier of this calendar.
     *
     * @return calendar name
     */
    String name();

    /**
     * Returns {@code true} if {@code date} is a business day (neither a weekend nor a holiday).
     *
     * @param date date to check (non-null)
     * @return {@code true} if {@code date} is a business day
     */
    boolean isBusinessDay(LocalDate date);

    /**
     * Returns {@code true} if {@code date} is a non-business day.
     *
     * @param date date to check (non-null)
     * @return {@code true} if {@code date} is a weekend or holiday
     */
    default boolean isHoliday(LocalDate date) {
        return !isBusinessDay(date);
    }

    /**
     * Adjusts {@code date} according to the given {@link BusinessDayConvention}.
     *
     * @param date date to adjust (non-null)
     * @param convention adjustment convention (non-null)
     * @return adjusted business date
     * @throws InvalidBondException if {@code date} or {@code convention} is null
     */
    default LocalDate adjust(LocalDate date, BusinessDayConvention convention) {
        if (date == null || convention == null) {
            throw new InvalidBondException("date and businessDayConvention must not be null.");
        }
        return switch (convention) {
            case UNADJUSTED -> date;
            case FOLLOWING -> shiftToBusinessDay(date, 1);
            case PRECEDING -> shiftToBusinessDay(date, -1);
            case MODIFIED_FOLLOWING -> {
                LocalDate following = shiftToBusinessDay(date, 1);
                yield following.getMonth() == date.getMonth()
                        ? following
                        : shiftToBusinessDay(date, -1);
            }
        };
    }

    private LocalDate shiftToBusinessDay(LocalDate start, int stepDays) {
        LocalDate current = start;
        while (!isBusinessDay(current)) {
            current = current.plusDays(stepDays);
        }
        return current;
    }
}
