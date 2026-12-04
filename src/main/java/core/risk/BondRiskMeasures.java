package core.risk;

import core.instrument.Bond;
import core.instrument.InvalidBondException;
import core.pricing.BondPricer;
import core.pricing.DiscountedCashFlow;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;

/**
 * Stateless risk calculations sharing the cumulative day-count times and present values
 * produced by {@link BondPricer}.
 */
public final class BondRiskMeasures {
    private static final MathContext MC = MathContext.DECIMAL128;

    private BondRiskMeasures() {
    }

    /**
     * Computes Macaulay duration as the PV-weighted average of cumulative payment times T_k,
     * modified duration as Macaulay divided by (1 + y/f), convexity as
     * sum(PV_k * T_k * (T_k + 1/f)) divided by price * (1 + y/f)^2, and DV01 as
     * modified duration * dirty price * 0.0001.
     *
     * @param bond bond instrument
     * @param yield annual nominal yield
     * @return immutable risk result
     */
    public static BondRiskResult calculate(Bond bond, BigDecimal yield) {
        if (bond == null || yield == null) {
            throw new InvalidBondException("bond and yield must not be null.");
        }

        List<DiscountedCashFlow> flows = BondPricer.discountedCashFlows(bond, yield);
        BigDecimal price = flows.stream()
                .map(DiscountedCashFlow::presentValue)
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right, MC));
        BigDecimal weightedTime = flows.stream()
                .map(flow -> flow.presentValue().multiply(flow.timeYears(), MC))
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right, MC));
        BigDecimal macaulay = weightedTime.divide(price, MC);
        BigDecimal frequency = BigDecimal.valueOf(bond.frequency().periodsPerYear());
        BigDecimal base = BigDecimal.ONE.add(yield.divide(frequency, MC), MC);
        BigDecimal modified = macaulay.divide(base, MC);
        BigDecimal oneOverFrequency = BigDecimal.ONE.divide(frequency, MC);
        BigDecimal baseSquared = base.multiply(base, MC);
        BigDecimal convexityNumerator = flows.stream()
                .map(flow -> {
                    BigDecimal time = flow.timeYears();
                    BigDecimal term = time.multiply(time.add(oneOverFrequency, MC), MC);
                    return flow.presentValue().multiply(term, MC).divide(baseSquared, MC);
                })
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right, MC));
        BigDecimal convexity = convexityNumerator.divide(price, MC);
        BigDecimal dv01 = modified.multiply(price, MC).multiply(new BigDecimal("0.0001"), MC);

        return new BondRiskResult(macaulay, modified, convexity, dv01);
    }
}