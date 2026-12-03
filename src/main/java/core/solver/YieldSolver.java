package core.solver;
import core.instrument.Bond;
import core.instrument.InvalidBondException;
import core.pricing.BondPricer;
import core.pricing.PriceConversions;
import java.math.BigDecimal;
import java.math.MathContext;
/** Stateless YTM solver reusing {@link BondPricer} for every price evaluation. */
public final class YieldSolver {
    private static final MathContext MC = MathContext.DECIMAL128;
    private static final BigDecimal YIELD_DOMAIN_MARGIN = new BigDecimal("1e-10");
    private YieldSolver() {}
    /**
     * Solves for the annual nominal yield using Newton-Raphson and bisection fallback.
     * Prices are converted to dirty basis when needed. Newton uses a central finite-difference
     * derivative; bisection maintains a monotone dirty-price bracket. Valid periodic yields
     * must satisfy {@code y > -f}, where {@code f} is the bond frequency. The configured
     * bracket is intersected with that domain by raising its lower bound to at least
     * {@code -f + 1e-10}; when this margin would consume the bracket, an interior point in
     * the remaining valid interval is used. If the configured upper bound is at or below
     * {@code -f}, the solve fails with {@link YieldSolverException} before pricing.
     * Assumes the bond has positive future cash flows.
     */
    public static YieldSolveResult solve(Bond bond, BigDecimal price, PriceBasis basis, YieldSolverConfig config) {
        if (bond == null || price == null || basis == null || config == null || price.signum() <= 0)
            throw new InvalidBondException("bond, positive price, basis, and config are required.");
        BigDecimal target = basis == PriceBasis.CLEAN ? PriceConversions.dirtyPrice(bond, price) : price;
        int f = bond.frequency().periodsPerYear();
        BigDecimal domainFloor = BigDecimal.valueOf(-f);
        BigDecimal hi = config.maximumYield();
        if (hi.compareTo(domainFloor) <= 0) {
            throw new YieldSolverException(config.initialGuess(),
                    "configured yield bracket does not intersect valid domain y > -f for frequency " + f);
        }
        BigDecimal configuredFloor = config.minimumYield().max(domainFloor);
        BigDecimal lo = config.minimumYield().max(domainFloor.add(YIELD_DOMAIN_MARGIN));
        if (lo.compareTo(hi) >= 0) {
            lo = configuredFloor.add(hi.subtract(configuredFloor).divide(BigDecimal.valueOf(2), MC));
        }
        BigDecimal flo = evaluate(bond, lo).subtract(target), fhi = evaluate(bond, hi).subtract(target);
        if (flo.signum() < 0 || fhi.signum() > 0)
            throw new YieldSolverException(config.initialGuess(), "target price is outside the configured yield bracket");
        BigDecimal x = config.initialGuess();
        if (x.compareTo(lo) <= 0 || x.compareTo(hi) >= 0) x = lo.add(hi).divide(BigDecimal.valueOf(2), MC);
        int newtonIterations = 0;
        String fallbackReason = "Newton-Raphson exceeded the iteration limit";
        for (; newtonIterations < config.maximumIterations(); newtonIterations++) {
            BigDecimal fx = evaluate(bond, x).subtract(target);
            if (fx.abs().compareTo(config.tolerance()) <= 0)
                return new YieldSolveResult(x, SolverMethod.NEWTON_RAPHSON, newtonIterations + 1);
            BigDecimal h = x.abs().multiply(new BigDecimal("1e-6"), MC).max(new BigDecimal("1e-7"));
            BigDecimal left = x.subtract(h), right = x.add(h);
            if (left.compareTo(lo) <= 0 || right.compareTo(hi) >= 0) {
                fallbackReason = "Newton derivative would leave the valid bracket"; break;
            }
            BigDecimal derivative = evaluate(bond, right).subtract(evaluate(bond, left))
                    .divide(h.multiply(BigDecimal.valueOf(2), MC), MC);
            if (derivative.abs().compareTo(new BigDecimal("1e-20")) < 0) {
                fallbackReason = "Newton derivative is near zero"; break;
            }
            BigDecimal next = x.subtract(fx.divide(derivative, MC), MC);
            if (next.compareTo(lo) <= 0 || next.compareTo(hi) >= 0) {
                fallbackReason = "Newton iterate left the valid bracket"; break;
            }
            x = next;
        }
        BigDecimal a = lo, b = hi, fa = flo;
        BigDecimal mid = x;
        for (int i = 1; i <= config.maximumIterations(); i++) {
            mid = a.add(b).divide(BigDecimal.valueOf(2), MC);
            BigDecimal fm = evaluate(bond, mid).subtract(target);
            if (fm.abs().compareTo(config.tolerance()) <= 0)
                return new YieldSolveResult(mid, SolverMethod.BISECTION, newtonIterations + i);
            if (fm.signum() > 0) { a = mid; fa = fm; } else b = mid;
            if (b.subtract(a).abs().compareTo(config.tolerance()) <= 0)
                return new YieldSolveResult(mid, SolverMethod.BISECTION, newtonIterations + i);
        }
        throw new YieldSolverException(mid, fallbackReason + "; bisection also exceeded " + config.maximumIterations() + " iterations");
    }
    private static BigDecimal evaluate(Bond bond, BigDecimal yield) {
        return BondPricer.price(bond, yield).dirtyPrice();
    }
}
