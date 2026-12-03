package core.schedule;

import core.calendar.BusinessCalendar;
import core.calendar.CalendarRegistry;
import core.instrument.Bond;
import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.InvalidBondException;
import core.instrument.StubConvention;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stateless backward coupon schedule generator.
 *
 * <p>Generates unadjusted period boundaries by stepping backward from {@code maturityDate}
 * in multiples of {@code 12 / frequency} months, optionally snapping to month-end when
 * {@code endOfMonth} is enabled and {@code maturityDate} is the last day of its month.
 * Irregular first periods follow either {@link StubConvention#SHORT_FIRST} or
 * {@link StubConvention#LONG_FIRST}. Each boundary date is then adjusted using the
 * supplied {@link BusinessCalendar} and {@link BusinessDayConvention}.</p>
 */
public final class ScheduleGenerator {

    private ScheduleGenerator() {
    }

    /**
     * Generates the {@link CouponSchedule} for a {@link Bond}, resolving its calendar via
     * {@link CalendarRegistry}.
     *
     * @param bond bond instrument (non-null)
     * @return immutable {@link CouponSchedule}
     */
    public static CouponSchedule generate(Bond bond) {
        if (bond == null) {
            throw new InvalidBondException("bond must not be null.");
        }
        BusinessCalendar calendar = CalendarRegistry.resolve(bond.calendarReference());
        return generate(
                bond.issueDate(),
                bond.maturityDate(),
                bond.frequency(),
                bond.businessDayConvention(),
                calendar,
                bond.endOfMonth(),
                bond.stubConvention());
    }

    /**
     * Generates an immutable {@link CouponSchedule} backward from {@code maturityDate}.
     *
     * @param issueDate schedule start date (non-null)
     * @param maturityDate schedule termination date (non-null, strictly after {@code issueDate})
     * @param frequency coupon frequency (non-null)
     * @param businessDayConvention business-day adjustment convention (non-null)
     * @param calendar business calendar used for date adjustment (non-null)
     * @param endOfMonth if {@code true} and {@code maturityDate} is month-end, snap stepped dates to month-end
     * @param stubConvention short or long stub handling for irregular first periods (non-null)
     * @return immutable {@link CouponSchedule}
     * @throws InvalidBondException if arguments are null or {@code maturityDate <= issueDate}
     */
    public static CouponSchedule generate(
            LocalDate issueDate,
            LocalDate maturityDate,
            CouponFrequency frequency,
            BusinessDayConvention businessDayConvention,
            BusinessCalendar calendar,
            boolean endOfMonth,
            StubConvention stubConvention) {

        if (issueDate == null || maturityDate == null || frequency == null
                || businessDayConvention == null || calendar == null || stubConvention == null) {
            throw new InvalidBondException("Schedule generation parameters must not be null.");
        }
        if (!maturityDate.isAfter(issueDate)) {
            throw new InvalidBondException(
                    "maturityDate (" + maturityDate + ") must be strictly after issueDate (" + issueDate + ").");
        }

        int stepMonths = frequency.monthsPerPeriod();
        boolean applyEom = endOfMonth && isEndOfMonth(maturityDate);

        List<LocalDate> backwardDates = new ArrayList<>();
        int step = 0;
        LocalDate stepped;
        while (true) {
            stepped = stepBackward(maturityDate, (long) step * stepMonths, applyEom);
            if (!stepped.isAfter(issueDate)) {
                break;
            }
            backwardDates.add(stepped);
            step++;
        }

        Collections.reverse(backwardDates);

        List<LocalDate> unadjusted = new ArrayList<>(backwardDates.size() + 1);
        unadjusted.add(issueDate);
        boolean hasStub = !stepped.equals(issueDate);
        if (hasStub && stubConvention == StubConvention.LONG_FIRST && backwardDates.size() >= 2) {
            // Merge the short stub with the first regular period by dropping the first interior date.
            unadjusted.addAll(backwardDates.subList(1, backwardDates.size()));
        } else {
            unadjusted.addAll(backwardDates);
        }

        List<LocalDate> adjusted = new ArrayList<>(unadjusted.size());
        for (LocalDate date : unadjusted) {
            LocalDate adj = calendar.adjust(date, businessDayConvention);
            if (adjusted.isEmpty() || adj.isAfter(adjusted.getLast())) {
                adjusted.add(adj);
            } else if (!adj.equals(adjusted.getLast())) {
                throw new InvalidBondException(
                        "Business-day adjustment inverted schedule order near " + date + " -> " + adj);
            }
        }

        if (adjusted.size() < 2) {
            throw new InvalidBondException("Adjusted schedule collapsed to fewer than 2 distinct dates.");
        }

        List<CouponPeriod> periods = new ArrayList<>(adjusted.size() - 1);
        for (int i = 0; i < adjusted.size() - 1; i++) {
            LocalDate start = adjusted.get(i);
            LocalDate end = adjusted.get(i + 1);
            periods.add(new CouponPeriod(start, end, end));
        }
        return new CouponSchedule(adjusted, periods);
    }

    private static LocalDate stepBackward(LocalDate maturityDate, long months, boolean applyEom) {
        LocalDate raw = maturityDate.minusMonths(months);
        return applyEom ? raw.withDayOfMonth(raw.lengthOfMonth()) : raw;
    }

    private static boolean isEndOfMonth(LocalDate date) {
        return date.getDayOfMonth() == date.lengthOfMonth();
    }
}
