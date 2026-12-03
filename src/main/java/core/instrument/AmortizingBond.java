package core.instrument;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Immutable amortizing coupon bond whose principal is repaid over a schedule of
 * {@link PrincipalRepayment} entries tied to coupon dates.
 *
 * <p>Validation enforces that principal repayments are strictly ascending, fall within
 * {@code (issueDate, maturityDate]}, and sum exactly to {@code faceValue}. During cash-flow
 * generation, each period's coupon is computed on the remaining outstanding principal.</p>
 *
 * @param faceValue initial notional principal ({@code > 0})
 * @param couponRate annual decimal coupon rate ({@code >= 0})
 * @param frequency coupon frequency ({@code 1, 2, 4, or 12})
 * @param issueDate bond issue date
 * @param maturityDate bond maturity date (strictly after {@code settlementDate})
 * @param settlementDate valuation settlement date (on or after {@code issueDate})
 * @param dayCountConvention day-count convention identifier
 * @param businessDayConvention business-day adjustment rule
 * @param calendarReference calendar identifier
 * @param endOfMonth whether end-of-month snapping is enabled
 * @param stubConvention stub handling for an irregular first period
 * @param principalRepayments immutable list of scheduled principal repayments summing to {@code faceValue}
 */
public record AmortizingBond(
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
        StubConvention stubConvention,
        List<PrincipalRepayment> principalRepayments) implements Bond {

    /**
     * Validates all bond fields and defensively copies {@code principalRepayments}.
     *
     * @throws InvalidBondException if any validation rule or amortization sum check fails
     */
    public AmortizingBond {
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
        principalRepayments = BondValidation.validateAmortization(
                faceValue, issueDate, maturityDate, principalRepayments);
    }

    /**
     * Convenience constructor defaulting {@code endOfMonth} to {@code false} and
     * {@code stubConvention} to {@link StubConvention#SHORT_FIRST}.
     *
     * @param faceValue initial notional principal ({@code > 0})
     * @param couponRate annual decimal coupon rate ({@code >= 0})
     * @param frequency coupon frequency
     * @param issueDate bond issue date
     * @param maturityDate bond maturity date
     * @param settlementDate valuation settlement date
     * @param dayCountConvention day-count convention identifier
     * @param businessDayConvention business-day adjustment rule
     * @param calendarReference calendar identifier
     * @param principalRepayments scheduled principal repayments summing to {@code faceValue}
     */
    public AmortizingBond(
            BigDecimal faceValue,
            BigDecimal couponRate,
            CouponFrequency frequency,
            LocalDate issueDate,
            LocalDate maturityDate,
            LocalDate settlementDate,
            String dayCountConvention,
            BusinessDayConvention businessDayConvention,
            String calendarReference,
            List<PrincipalRepayment> principalRepayments) {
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
                StubConvention.SHORT_FIRST,
                principalRepayments);
    }
}
