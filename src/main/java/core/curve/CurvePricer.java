package core.curve;

import core.instrument.Bond;
import core.instrument.InvalidBondException;
import core.pricing.AccruedInterestCalculator;
import core.pricing.BondPricer;
import core.pricing.DiscountedCashFlow;
import core.pricing.PriceConversions;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;

/**
 * Stateless curve-based bond pricing.
 *
 * <p>Discounts each future cash flow at its own continuously-dated zero rate plus a flat
 * spread {@code s}, using {@code DF(t) = (1 + (z(t) + s) / m)^(-m * t)} where {@code m} is the
 * bond's coupon frequency and {@code t} is the cash-flow time in years. Both the cash flows
 * and their times {@code t} are taken directly from {@link BondPricer}; each per-flow discount
 * factor is obtained by evaluating the reference pricer at that flow's own rate {@code z(t) + s},
 * so the arithmetic, compounding convention and {@link MathContext} match the reference path
 * exactly. Accrued interest and clean price reuse {@link AccruedInterestCalculator} and
 * {@link PriceConversions}.</p>
 */
public final class CurvePricer {

    private static final MathContext MC = MathContext.DECIMAL128;

    private CurvePricer() {
    }

    /**
     * Immutable curve pricing result.
     *
     * @param dirtyPrice present value of all future cash flows under the curve and spread
     * @param cleanPrice dirty price minus accrued interest
     * @param accruedInterest accrued coupon interest at settlement
     * @param extrapolated {@code true} when any cash-flow time fell outside the curve range
     */
    public record Result(BigDecimal dirtyPrice, BigDecimal cleanPrice, BigDecimal accruedInterest, boolean extrapolated) {
        /** Validates non-null components. */
        public Result {
            if (dirtyPrice == null || cleanPrice == null || accruedInterest == null) {
                throw new IllegalArgumentException("Curve pricing result fields must not be null.");
            }
        }
    }

    /**
     * Prices {@code bond} off {@code curve} with a flat additive spread {@code spread}.
     *
     * @param bond immutable bond instrument (non-null)
     * @param curve zero-rate curve (non-null)
     * @param spread flat additive spread in decimal (non-null)
     * @return immutable {@link Result} with dirty price, clean price, accrued interest and extrapolation flag
     * @throws InvalidBondException if {@code bond}, {@code curve} or {@code spread} is null
     * @throws CurvePricingException if {@code z(t) + s <= -m} for any cash flow
     */
    public static Result price(Bond bond, ZeroCurve curve, BigDecimal spread) {
        if (bond == null || curve == null || spread == null) {
            throw new InvalidBondException("bond, curve, and spread must not be null.");
        }
        BigDecimal domainFloor = BigDecimal.valueOf(-bond.frequency().periodsPerYear());

        List<DiscountedCashFlow> flows = BondPricer.discountedCashFlows(bond, BigDecimal.ZERO);
        boolean extrapolated = false;
        BigDecimal dirtyPrice = BigDecimal.ZERO;

        for (int index = 0; index < flows.size(); index++) {
            BigDecimal time = flows.get(index).timeYears();
            ZeroCurve.Rate zero = curve.zeroRate(time);
            extrapolated = extrapolated || zero.extrapolated();

            BigDecimal rate = zero.rate().add(spread, MC);
            if (rate.compareTo(domainFloor) <= 0) {
                throw new CurvePricingException(
                        "Effective discount rate z(t)+s (" + rate + ") must satisfy z(t)+s > -m for frequency "
                                + bond.frequency().periodsPerYear() + " at t=" + time);
            }

            BigDecimal presentValue = BondPricer.discountedCashFlows(bond, rate).get(index).presentValue();
            dirtyPrice = dirtyPrice.add(presentValue, MC);
        }

        BigDecimal accrued = AccruedInterestCalculator.accruedInterest(bond);
        BigDecimal clean = PriceConversions.cleanPrice(bond, dirtyPrice);
        return new Result(dirtyPrice, clean, accrued, extrapolated);
    }

    /**
     * Convenience accessor returning only the dirty price produced by
     * {@link #price(Bond, ZeroCurve, BigDecimal)}.
     *
     * @param bond immutable bond instrument
     * @param curve zero-rate curve
     * @param spread flat additive spread
     * @return dirty price under the curve and spread
     */
    public static BigDecimal dirtyPrice(Bond bond, ZeroCurve curve, BigDecimal spread) {
        return price(bond, curve, spread).dirtyPrice();
    }
}
