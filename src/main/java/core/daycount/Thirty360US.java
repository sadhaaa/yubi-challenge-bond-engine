package core.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * US 30/360 (Bond Basis / ISDA 2006 Section 4.16(f)) day-count convention.
 *
 * <p>Adjustment rules for {@code startDate = (y1, m1, d1)} and {@code endDate = (y2, m2, d2)}
 * when {@code startDate <= endDate}:</p>
 * <ol>
 *   <li>If both {@code startDate} and {@code endDate} are the last day of February, set {@code d2 = 30}.</li>
 *   <li>If {@code startDate} is the last day of February, set {@code d1 = 30}.</li>
 *   <li>If {@code d2 == 31} and {@code d1 == 30} or {@code d1 == 31}, set {@code d2 = 30}.</li>
 *   <li>If {@code d1 == 31}, set {@code d1 = 30}.</li>
 * </ol>
 * <p>Formula: {@code dayCount = 360*(y2 - y1) + 30*(m2 - m1) + (d2 - d1)},
 * {@code yearFraction = dayCount / 360}.</p>
 */
public final class Thirty360US implements DayCountConvention {

    /** Canonical identifier {@code "30/360US"}. */
    public static final String NAME = "30/360US";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public long dayCount(LocalDate startDate, LocalDate endDate) {
        DayCountSupport.validateDates(startDate, endDate);
        if (endDate.isBefore(startDate)) {
            return -dayCount(endDate, startDate);
        }
        int d1 = startDate.getDayOfMonth();
        int d2 = endDate.getDayOfMonth();
        boolean startEndFeb = DayCountSupport.isLastDayOfFebruary(startDate);
        boolean endEndFeb = DayCountSupport.isLastDayOfFebruary(endDate);

        if (startEndFeb && endEndFeb) {
            d2 = 30;
        }
        if (startEndFeb) {
            d1 = 30;
        }
        if (d2 == 31 && (d1 == 30 || d1 == 31)) {
            d2 = 30;
        }
        if (d1 == 31) {
            d1 = 30;
        }
        return DayCountSupport.thirty360DayCount(startDate, endDate, d1, d2);
    }

    @Override
    public BigDecimal yearFraction(LocalDate startDate, LocalDate endDate) {
        return DayCountSupport.divideByBasis(dayCount(startDate, endDate), DayCountSupport.DAYS_360);
    }
}
