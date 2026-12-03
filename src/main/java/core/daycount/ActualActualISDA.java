package core.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Actual/Actual (ISDA 2006 Section 4.16(b)) day-count convention.
 *
 * <p>Splits {@code [startDate, endDate)} across calendar year boundaries and sums
 * {@code daysInYear / lengthOfYear} for each spanned calendar year, where
 * {@code lengthOfYear} is {@code 366} for leap years and {@code 365} otherwise.</p>
 */
public final class ActualActualISDA implements DayCountConvention {

    /** Canonical identifier {@code "ACT/ACT-ISDA"}. */
    public static final String NAME = "ACT/ACT-ISDA";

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
        DayCountSupport.validateDates(startDate, endDate);
        if (startDate.equals(endDate)) {
            return BigDecimal.ZERO;
        }
        if (endDate.isBefore(startDate)) {
            return yearFraction(endDate, startDate).negate();
        }

        int startYear = startDate.getYear();
        int endYear = endDate.getYear();

        if (startYear == endYear) {
            long days = ChronoUnit.DAYS.between(startDate, endDate);
            return BigDecimal.valueOf(days).divide(yearBasis(startYear), DayCountSupport.PRECISION);
        }

        BigDecimal total = BigDecimal.ZERO;

        LocalDate nextYearStart = LocalDate.of(startYear + 1, 1, 1);
        long daysInFirstYear = ChronoUnit.DAYS.between(startDate, nextYearStart);
        total = total.add(BigDecimal.valueOf(daysInFirstYear).divide(yearBasis(startYear), DayCountSupport.PRECISION));

        int fullYears = endYear - startYear - 1;
        if (fullYears > 0) {
            total = total.add(BigDecimal.valueOf(fullYears));
        }

        LocalDate endYearStart = LocalDate.of(endYear, 1, 1);
        long daysInLastYear = ChronoUnit.DAYS.between(endYearStart, endDate);
        if (daysInLastYear > 0) {
            total = total.add(BigDecimal.valueOf(daysInLastYear).divide(yearBasis(endYear), DayCountSupport.PRECISION));
        }
        return total;
    }

    private static BigDecimal yearBasis(int year) {
        return BigDecimal.valueOf(LocalDate.of(year, 1, 1).lengthOfYear());
    }
}
