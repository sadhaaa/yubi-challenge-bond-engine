package core.pricing;
import core.cashflow.CashFlow;
import java.math.BigDecimal;
/** Immutable present-value data shared by price and risk calculations. */
public record DiscountedCashFlow(CashFlow cashFlow, BigDecimal periodExponent, BigDecimal timeYears, BigDecimal presentValue) {
    /** Validates all components. */
    public DiscountedCashFlow {
        if (cashFlow == null || periodExponent == null || timeYears == null || presentValue == null)
            throw new IllegalArgumentException("Discounted cash-flow fields must not be null.");
    }
}
