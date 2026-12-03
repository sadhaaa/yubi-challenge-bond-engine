package core.pricing;

import core.instrument.InvalidBondException;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Immutable valuation result produced by {@link BondPricer}.
 *
 * @param dirtyPrice present value (dirty price) of all future cash flows strictly after {@code settlementDate}
 * @param yield annual nominal yield-to-maturity used to discount cash flows
 * @param settlementDate valuation settlement date
 * @param periodFractionRemaining fraction {@code w} of the current coupon period remaining from settlement
 *                                (or compounding periods remaining for zero-coupon bonds)
 * @param remainingCashFlowCount number of future cash flows included in the present value sum
 */
public record BondPriceResult(
        BigDecimal dirtyPrice,
        BigDecimal yield,
        LocalDate settlementDate,
        BigDecimal periodFractionRemaining,
        int remainingCashFlowCount) {

    /**
     * Validates non-null result fields and positive cash flow count.
     *
     * @throws InvalidBondException if any field is null or {@code remainingCashFlowCount <= 0}
     */
    public BondPriceResult {
        if (dirtyPrice == null || yield == null || settlementDate == null || periodFractionRemaining == null) {
            throw new InvalidBondException("BondPriceResult fields must not be null.");
        }
        if (remainingCashFlowCount <= 0) {
            throw new InvalidBondException("remainingCashFlowCount must be positive.");
        }
    }
}
