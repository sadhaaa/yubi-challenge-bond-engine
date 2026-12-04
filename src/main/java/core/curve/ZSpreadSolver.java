package core.curve;

import core.instrument.Bond;
import core.instrument.InvalidBondException;
import core.pricing.BondPricer;
import core.pricing.DiscountedCashFlow;
import core.solver.SolverMethod;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;

/**
 * Stateless z-spread solver reusing {@link CurvePricer} for every price evaluation.
 *
 * <p>Solves for the flat additive spread {@code s} such that the curve dirty price of a bond
 * equals a target dirty price. Uses bracketed Newton-Raphson with a bisection fallback, the
 * same numerical pattern as {@link core.solver.YieldSolver}. The dirty price is monotonically
 * decreasing in {@code s}, so the bracket keeps the low-spread end where the price residual is
 * non-negative and the high-spread end where it is non-positive. The lower bracket bound is
 * raised to stay inside the pricing domain {@code z(t) + s > -m} for every cash flow.</p>
 */
public final class ZSpreadSolver {

    private static final MathContext MC = MathContext.DECIMAL128;
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal TOLERANCE = new BigDecimal("1e-10");
    private static final int MAXIMUM_ITERATIONS = 100;
    private static final BigDecimal DOMAIN_MARGIN = new BigDecimal("1e-10");
    private static final BigDecimal LOWER_SPREAD = new BigDecimal("-0.5");
    private static final BigDecimal UPPER_SPREAD = new BigDecimal("10");
    private static final BigDecimal INITIAL_GUESS = BigDecimal.ZERO;
    private static final BigDecimal STEP_RELATIVE = new BigDecimal("1e-6");
    private static final BigDecimal STEP_MINIMUM = new BigDecimal("1e-7");
    private static final BigDecimal DERIVATIVE_FLOOR = new BigDecimal("1e-20");

    private ZSpreadSolver() {
    }

    /**
     * Solves for the flat z-spread that reprices {@code bond} off {@code curve} to
     * {@code targetDirtyPrice}.
     *
     * @param bond immutable bond instrument (non-null)
     * @param curve zero-rate curve (non-null)
     * @param targetDirtyPrice target dirty price (strictly positive)
     * @return immutable {@link ZSpreadSolveResult}
     * @throws InvalidBondException if any argument is null or the target price is not positive
     * @throws ZSpreadSolverException if the target is outside the spread bracket or neither method converges
     */
    public static ZSpreadSolveResult solve(Bond bond, ZeroCurve curve, BigDecimal targetDirtyPrice) {
        if (bond == null || curve == null || targetDirtyPrice == null || targetDirtyPrice.signum() <= 0) {
            throw new InvalidBondException("bond, curve, and a positive target dirty price are required.");
        }

        int frequency = bond.frequency().periodsPerYear();
        List<DiscountedCashFlow> flows = BondPricer.discountedCashFlows(bond, BigDecimal.ZERO);
        BigDecimal minimumRate = null;
        for (DiscountedCashFlow flow : flows) {
            BigDecimal rate = curve.zeroRate(flow.timeYears()).rate();
            minimumRate = minimumRate == null ? rate : minimumRate.min(rate);
        }
        BigDecimal domainFloor = BigDecimal.valueOf(-frequency).subtract(minimumRate, MC);
        BigDecimal lo = LOWER_SPREAD.max(domainFloor.add(DOMAIN_MARGIN, MC));
        BigDecimal hi = UPPER_SPREAD;
        if (lo.compareTo(hi) >= 0) {
            throw new ZSpreadSolverException(lo, "spread search bracket is empty for this curve and frequency " + frequency);
        }

        BigDecimal flo = evaluate(bond, curve, lo).subtract(targetDirtyPrice, MC);
        BigDecimal fhi = evaluate(bond, curve, hi).subtract(targetDirtyPrice, MC);
        if (flo.signum() < 0 || fhi.signum() > 0) {
            throw new ZSpreadSolverException(INITIAL_GUESS, "target price is outside the spread search bracket");
        }

        BigDecimal x = INITIAL_GUESS;
        if (x.compareTo(lo) <= 0 || x.compareTo(hi) >= 0) {
            x = lo.add(hi, MC).divide(TWO, MC);
        }

        int newtonIterations = 0;
        String fallbackReason = "Newton-Raphson exceeded the iteration limit";
        for (; newtonIterations < MAXIMUM_ITERATIONS; newtonIterations++) {
            BigDecimal fx = evaluate(bond, curve, x).subtract(targetDirtyPrice, MC);
            if (fx.abs().compareTo(TOLERANCE) <= 0) {
                return new ZSpreadSolveResult(x, SolverMethod.NEWTON_RAPHSON, newtonIterations + 1);
            }
            BigDecimal h = x.abs().multiply(STEP_RELATIVE, MC).max(STEP_MINIMUM);
            BigDecimal left = x.subtract(h, MC);
            BigDecimal right = x.add(h, MC);
            if (left.compareTo(lo) <= 0 || right.compareTo(hi) >= 0) {
                fallbackReason = "Newton derivative would leave the valid bracket";
                break;
            }
            BigDecimal derivative = evaluate(bond, curve, right).subtract(evaluate(bond, curve, left), MC)
                    .divide(h.multiply(TWO, MC), MC);
            if (derivative.abs().compareTo(DERIVATIVE_FLOOR) < 0) {
                fallbackReason = "Newton derivative is near zero";
                break;
            }
            BigDecimal next = x.subtract(fx.divide(derivative, MC), MC);
            if (next.compareTo(lo) <= 0 || next.compareTo(hi) >= 0) {
                fallbackReason = "Newton iterate left the valid bracket";
                break;
            }
            x = next;
        }

        BigDecimal a = lo;
        BigDecimal b = hi;
        BigDecimal mid = x;
        for (int i = 1; i <= MAXIMUM_ITERATIONS; i++) {
            mid = a.add(b, MC).divide(TWO, MC);
            BigDecimal fm = evaluate(bond, curve, mid).subtract(targetDirtyPrice, MC);
            if (fm.abs().compareTo(TOLERANCE) <= 0) {
                return new ZSpreadSolveResult(mid, SolverMethod.BISECTION, newtonIterations + i);
            }
            if (fm.signum() > 0) {
                a = mid;
            } else {
                b = mid;
            }
            if (b.subtract(a, MC).abs().compareTo(TOLERANCE) <= 0) {
                return new ZSpreadSolveResult(mid, SolverMethod.BISECTION, newtonIterations + i);
            }
        }
        throw new ZSpreadSolverException(mid,
                fallbackReason + "; bisection also exceeded " + MAXIMUM_ITERATIONS + " iterations");
    }

    private static BigDecimal evaluate(Bond bond, ZeroCurve curve, BigDecimal spread) {
        return CurvePricer.dirtyPrice(bond, curve, spread);
    }
}
