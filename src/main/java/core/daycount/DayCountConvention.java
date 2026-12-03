package core.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Strategy interface for bond day-count conventions.
 *
 * <p>Each implementation computes the convention-adjusted day count and year fraction
 * between two dates using {@link BigDecimal} arithmetic. Adding a new convention requires
 * implementing this interface in a new class.</p>
 */
public interface DayCountConvention {

    /**
     * Returns the canonical identifier for this convention (e.g. {@code "30/360US"}).
     *
     * @return canonical convention name
     */
    String name();

    /**
     * Computes the number of days between {@code startDate} (inclusive) and
     * {@code endDate} (exclusive) under this convention.
     *
     * @param startDate period start date (non-null)
     * @param endDate period end date (non-null)
     * @return signed day count (negative if {@code endDate < startDate})
     */
    long dayCount(LocalDate startDate, LocalDate endDate);

    /**
     * Computes the year fraction between {@code startDate} (inclusive) and
     * {@code endDate} (exclusive) under this convention.
     *
     * @param startDate period start date (non-null)
     * @param endDate period end date (non-null)
     * @return signed year fraction in {@link BigDecimal}
     */
    BigDecimal yearFraction(LocalDate startDate, LocalDate endDate);
}
