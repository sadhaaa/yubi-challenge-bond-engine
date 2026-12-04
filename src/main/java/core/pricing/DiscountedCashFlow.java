package core.pricing;

import core.cashflow.CashFlow;
import java.math.BigDecimal;

/**
 * Immutable present-value data shared by price and risk calculations.
 *
 * @param cashFlow cash flow being discounted
 * @param periodExponent periodic compounding exponent, equal to frequency times cumulative time in years
 * @param timeYears cumulative payment time in years under the bond's day-count convention
 * @param presentValue present value of the cash flow
 */
public record DiscountedCashFlow(
        CashFlow cashFlow,
        BigDecimal periodExponent,
        BigDecimal timeYears,
        BigDecimal presentValue) {
    /**
     * Validates all components.
     */
    public DiscountedCashFlow {
        if (cashFlow == null || periodExponent == null || timeYears == null || presentValue == null) {
            throw new IllegalArgumentException("Discounted cash-flow fields must not be null.");
        }
    }
}