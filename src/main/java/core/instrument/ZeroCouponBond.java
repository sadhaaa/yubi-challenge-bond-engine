package core.instrument;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Immutable zero-coupon bond paying no periodic coupons and redeeming {@code faceValue}
 * in a single payment at maturity.
 *
 * <p>Assumes {@code couponRate} is zero and uses {@code frequency} solely as the yield
 * compounding frequency when pricing.</p>
 *
 * @param faceValue redemption principal ({@code > 0})
 * @param couponRate must be numerically equal to {@code 0}
 * @param frequency compounding frequency ({@code 1, 2, 4, or 12})
 * @param issueDate bond issue date
 * @param maturityDate bond maturity date (strictly after {@code settlementDate})
 * @param settlementDate valuation settlement date (on or after {@code issueDate})
 * @param dayCountConvention day-count convention identifier
 * @param businessDayConvention business-day adjustment rule
 * @param calendarReference calendar identifier
 * @param endOfMonth end-of-month flag
 * @param stubConvention stub convention
 */
public record ZeroCouponBond(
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
     * Validates all bond parameters and enforces that {@code couponRate == 0}.
     *
     * @throws InvalidBondException if validation fails or {@code couponRate != 0}
     */
    public ZeroCouponBond {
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
        if (couponRate.compareTo(BigDecimal.ZERO) != 0) {
            throw new InvalidBondException("ZeroCouponBond couponRate must be 0, got: " + couponRate);
        }
        dayCountConvention = dayCountConvention.trim();
        calendarReference = calendarReference.trim();
    }

    /**
     * Convenience constructor setting {@code couponRate} to {@link BigDecimal#ZERO},
     * {@code endOfMonth} to {@code false}, and {@code stubConvention} to {@link StubConvention#SHORT_FIRST}.
     *
     * @param faceValue redemption principal ({@code > 0})
     * @param frequency compounding frequency
     * @param issueDate bond issue date
     * @param maturityDate bond maturity date
     * @param settlementDate valuation settlement date
     * @param dayCountConvention day-count convention identifier
     * @param businessDayConvention business-day adjustment rule
     * @param calendarReference calendar identifier
     */
    public ZeroCouponBond(
            BigDecimal faceValue,
            CouponFrequency frequency,
            LocalDate issueDate,
            LocalDate maturityDate,
            LocalDate settlementDate,
            String dayCountConvention,
            BusinessDayConvention businessDayConvention,
            String calendarReference) {
        this(
                faceValue,
                BigDecimal.ZERO,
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
     * Convenience constructor accepting an integer compounding frequency ({@code 1, 2, 4, or 12}).
     *
     * @param faceValue redemption principal ({@code > 0})
     * @param frequencyPerYear compounding periods per year ({@code 1, 2, 4, or 12})
     * @param issueDate bond issue date
     * @param maturityDate bond maturity date
     * @param settlementDate valuation settlement date
     * @param dayCountConvention day-count convention identifier
     * @param businessDayConvention business-day adjustment rule
     * @param calendarReference calendar identifier
     */
    public ZeroCouponBond(
            BigDecimal faceValue,
            int frequencyPerYear,
            LocalDate issueDate,
            LocalDate maturityDate,
            LocalDate settlementDate,
            String dayCountConvention,
            BusinessDayConvention businessDayConvention,
            String calendarReference) {
        this(
                faceValue,
                CouponFrequency.fromPeriodsPerYear(frequencyPerYear),
                issueDate,
                maturityDate,
                settlementDate,
                dayCountConvention,
                businessDayConvention,
                calendarReference);
    }
}
