package core.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Actual/360 day-count convention.
 *
 * <p>Formula: {@code dayCount = actual calendar days between startDate and endDate},
 * {@code yearFraction = dayCount / 360}.</p>
 */
public final class Actual360 implements DayCountConvention {

    /** Canonical identifier {@code "ACT/360"}. */
    public static final String NAME = "ACT/360";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public long dayCount(LocalDate startDate, LocalDate endDate) {
        DayCountSupport.validateDates(startDate, endDate);
        return ChronoUnit.DAYS.between(startDate, endDate);
    }

    @Override
    public BigDecimal yearFraction(LocalDate startDate, LocalDate endDate) {
        return DayCountSupport.divideByBasis(dayCount(startDate, endDate), DayCountSupport.DAYS_360);
    }
}
