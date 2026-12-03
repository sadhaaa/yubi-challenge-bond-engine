package core.instrument;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Immutable fixed-rate bullet coupon bond.
 *
 * <p>Pays periodic coupons {@code faceValue * couponRate * yearFraction(periodStart, periodEnd)}
 * on each scheduled coupon date and repays full {@code faceValue} at maturity.</p>
 *
 * @param faceValue notional principal ({@code > 0})
 * @param couponRate annual decimal coupon rate ({@code >= 0})
 * @param frequency coupon frequency ({@code 1, 2, 4, or 12})
 * @param issueDate bond issue date
 * @param maturityDate bond maturity date (strictly after {@code settlementDate})
 * @param settlementDate valuation settlement date (on or after {@code issueDate})
 * @param dayCountConvention day-count convention identifier
 * @param businessDayConvention business-day adjustment rule
 * @param calendarReference calendar identifier
 * @param endOfMonth whether to apply end-of-month snapping when generating schedule dates
 * @param stubConvention stub handling for an irregular first period
 */
public record FixedRateBond(
        BigDecimal faceValue,
        BigDecimal couponRate,
        CouponFrequency frequency,
        LocalDate issueDate,
        LocalDate maturityDate,
        LocalDate settlementDate,
        String dayCountConvention,
        BusinessDayConvention businessDayConvention,
        String calendarReference,
        boolean endOfMonth,
        StubConvention stubConvention) implements Bond {

    /**
     * Validates all bond parameters and trims string identifiers.
     *
     * @throws InvalidBondException if any validation constraint is violated
     */
    public FixedRateBond {
        BondValidation.validateCommon(
                faceValue,
                couponRate,
                frequency,
                issueDate,
                maturityDate,
                settlementDate,
                dayCountConvention,
                businessDayConvention,
                calendarReference,
                stubConvention);
        dayCountConvention = dayCountConvention.trim();
        calendarReference = calendarReference.trim();
    }

    /**
     * Convenience constructor defaulting {@code endOfMonth} to {@code false} and
     * {@code stubConvention} to {@link StubConvention#SHORT_FIRST}.
     *
     * @param faceValue notional principal ({@code > 0})
     * @param couponRate annual decimal coupon rate ({@code >= 0})
     * @param frequency coupon frequency
     * @param issueDate bond issue date
     * @param maturityDate bond maturity date
     * @param settlementDate valuation settlement date
     * @param dayCountConvention day-count convention identifier
     * @param businessDayConvention business-day adjustment rule
     * @param calendarReference calendar identifier
     */
    public FixedRateBond(
            BigDecimal faceValue,
            BigDecimal couponRate,
            CouponFrequency frequency,
            LocalDate issueDate,
            LocalDate maturityDate,
            LocalDate settlementDate,
            String dayCountConvention,
            BusinessDayConvention businessDayConvention,
            String calendarReference) {
        this(
                faceValue,
                couponRate,
                frequency,
                issueDate,
                maturityDate,
                settlementDate,
                dayCountConvention,
                businessDayConvention,
                calendarReference,
                false,
                StubConvention.SHORT_FIRST);
    }

    /**
     * Convenience constructor accepting an integer periods-per-year frequency ({@code 1, 2, 4, or 12}).
     *
     * @param faceValue notional principal ({@code > 0})
     * @param couponRate annual decimal coupon rate ({@code >= 0})
     * @param frequencyPerYear coupon periods per year ({@code 1, 2, 4, or 12})
     * @param issueDate bond issue date
     * @param maturityDate bond maturity date
     * @param settlementDate valuation settlement date
     * @param dayCountConvention day-count convention identifier
     * @param businessDayConvention business-day adjustment rule
     * @param calendarReference calendar identifier
     */
    public FixedRateBond(
            BigDecimal faceValue,
            BigDecimal couponRate,
            int frequencyPerYear,
            LocalDate issueDate,
            LocalDate maturityDate,
            LocalDate settlementDate,
            String dayCountConvention,
            BusinessDayConvention businessDayConvention,
            String calendarReference) {
        this(
                faceValue,
                couponRate,
                CouponFrequency.fromPeriodsPerYear(frequencyPerYear),
                issueDate,
                maturityDate,
                settlementDate,
                dayCountConvention,
                businessDayConvention,
                calendarReference);
    }
}
