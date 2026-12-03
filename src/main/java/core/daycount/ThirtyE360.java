package core.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * European 30E/360 (Eurobond Basis / ISDA 2006 Section 4.16(g)) day-count convention.
 *
 * <p>Adjustment rules: if {@code d1 == 31}, set {@code d1 = 30}; if {@code d2 == 31}, set {@code d2 = 30}.
 * End-of-February dates are not adjusted.</p>
 * <p>Formula: {@code dayCount = 360*(y2 - y1) + 30*(m2 - m1) + (d2 - d1)},
 * {@code yearFraction = dayCount / 360}.</p>
 */
public final class ThirtyE360 implements DayCountConvention {

    /** Canonical identifier {@code "30E/360"}. */
    public static final String NAME = "30E/360";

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
        int d1 = Math.min(startDate.getDayOfMonth(), 30);
        int d2 = Math.min(endDate.getDayOfMonth(), 30);
        return DayCountSupport.thirty360DayCount(startDate, endDate, d1, d2);
    }

    @Override
    public BigDecimal yearFraction(LocalDate startDate, LocalDate endDate) {
        return DayCountSupport.divideByBasis(dayCount(startDate, endDate), DayCountSupport.DAYS_360);
    }
}
