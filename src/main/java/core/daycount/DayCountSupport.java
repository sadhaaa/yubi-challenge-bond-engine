package core.daycount;

import core.instrument.InvalidBondException;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.time.Month;

/**
 * Shared validation and arithmetic helpers for day-count conventions.
 */
final class DayCountSupport {

    static final MathContext PRECISION = MathContext.DECIMAL128;
    static final BigDecimal DAYS_360 = BigDecimal.valueOf(360);
    static final BigDecimal DAYS_365 = BigDecimal.valueOf(365);

    private DayCountSupport() {
    }

    static void validateDates(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new InvalidBondException("startDate and endDate must not be null.");
        }
    }

    static boolean isLastDayOfFebruary(LocalDate date) {
        return date.getMonth() == Month.FEBRUARY && date.getDayOfMonth() == date.lengthOfMonth();
    }

    static long thirty360DayCount(LocalDate start, LocalDate end, int d1, int d2) {
        long yDiff = end.getYear() - start.getYear();
        long mDiff = end.getMonthValue() - start.getMonthValue();
        long dDiff = d2 - d1;
        return 360L * yDiff + 30L * mDiff + dDiff;
    }

    static BigDecimal divideByBasis(long days, BigDecimal basis) {
        if (days == 0L) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(days).divide(basis, PRECISION);
    }
}
