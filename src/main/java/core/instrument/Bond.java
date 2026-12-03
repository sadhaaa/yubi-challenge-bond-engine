package core.instrument;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Common immutable contract for all supported bond instruments.
 *
 * <p>All monetary and rate quantities use {@link BigDecimal}; coupon rates are expressed
 * as annual decimals (for example, {@code 0.08} represents 8% per annum).</p>
 */
public sealed interface Bond permits FixedRateBond, ZeroCouponBond, AmortizingBond {

    /**
     * Returns the face (par/notional) value of the bond ({@code > 0}).
     *
     * @return face value
     */
    BigDecimal faceValue();

    /**
     * Returns the annual coupon rate as a decimal ({@code >= 0}, e.g. {@code 0.075} for 7.5%).
     *
     * @return annual coupon rate
     */
    BigDecimal couponRate();

    /**
     * Returns the coupon / compounding frequency.
     *
     * @return coupon frequency
     */
    CouponFrequency frequency();

    /**
     * Returns the bond issue (accrual start) date.
     *
     * @return issue date
     */
    LocalDate issueDate();

    /**
     * Returns the bond maturity (redemption) date.
     *
     * @return maturity date
     */
    LocalDate maturityDate();

    /**
     * Returns the valuation settlement date.
     *
     * @return settlement date
     */
    LocalDate settlementDate();

    /**
     * Returns the day-count convention identifier (e.g. {@code "30/360US"}, {@code "ACT/ACT-ISDA"}).
     *
     * @return day-count convention name
     */
    String dayCountConvention();

    /**
     * Returns the business-day adjustment convention.
     *
     * @return business-day convention
     */
    BusinessDayConvention businessDayConvention();

    /**
     * Returns the calendar reference identifier (e.g. {@code "WEEKEND_ONLY"} or holiday calendar name/path).
     *
     * @return calendar reference
     */
    String calendarReference();

    /**
     * Indicates whether end-of-month rule is applied during schedule generation.
     *
     * @return {@code true} if end-of-month snapping is enabled
     */
    boolean endOfMonth();

    /**
     * Returns the stub convention used for irregular first coupon periods.
     *
     * @return stub convention
     */
    StubConvention stubConvention();
}
