package core.curve;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;

/**
 * Immutable zero-rate curve: a sorted list of {@code (tenorYears, zeroRate)} points with
 * linear interpolation on zero rates and flat extrapolation outside the curve range.
 *
 * <p>Zero rates are nominal annual rates expressed as decimals (for example {@code 0.045}
 * for 4.5%). Interpolation and extrapolation use {@link BigDecimal} arithmetic at the same
 * {@link MathContext#DECIMAL128} precision as the pricing reference path.</p>
 *
 * @param points sorted curve points (at least two, strictly increasing positive tenors)
 */
public record ZeroCurve(List<Point> points) {

    private static final MathContext MC = MathContext.DECIMAL128;

    /**
     * A single curve knot.
     *
     * @param tenorYears time in years ({@code > 0})
     * @param zeroRate nominal annual zero rate as a decimal
     */
    public record Point(BigDecimal tenorYears, BigDecimal zeroRate) {
        /** Validates that both components are present. */
        public Point {
            if (tenorYears == null || zeroRate == null) {
                throw new IllegalArgumentException("Curve point tenorYears and zeroRate must not be null.");
            }
        }
    }

    /**
     * Result of a curve lookup.
     *
     * @param rate interpolated or flat-extrapolated zero rate
     * @param extrapolated {@code true} when {@code t} fell outside the curve range
     */
    public record Rate(BigDecimal rate, boolean extrapolated) {
        /** Validates that the rate is present. */
        public Rate {
            if (rate == null) {
                throw new IllegalArgumentException("Curve rate must not be null.");
            }
        }
    }

    /**
     * Validates the curve and stores an immutable copy of its points.
     *
     * @throws IllegalArgumentException if there are fewer than two points, any tenor is not
     *     strictly positive, tenors are not strictly increasing, or any rate is not finite
     */
    public ZeroCurve {
        if (points == null || points.size() < 2) {
            throw new IllegalArgumentException("ZeroCurve requires at least two points.");
        }
        points = List.copyOf(points);
        BigDecimal previousTenor = null;
        for (Point point : points) {
            if (point.tenorYears().signum() <= 0) {
                throw new IllegalArgumentException("Curve tenors must be strictly positive, got: " + point.tenorYears());
            }
            if (previousTenor != null && point.tenorYears().compareTo(previousTenor) <= 0) {
                throw new IllegalArgumentException("Curve tenors must be strictly increasing, got: " + point.tenorYears());
            }
            previousTenor = point.tenorYears();
        }
    }

    /**
     * Returns the zero rate at time {@code t} years using linear interpolation on zero rates,
     * with flat extrapolation below the first tenor and above the last tenor. The returned
     * {@link Rate} carries {@code extrapolated = true} when {@code t} lies strictly outside the
     * curve range.
     *
     * @param t time in years (non-null)
     * @return interpolated or flat-extrapolated zero rate with extrapolation flag
     */
    public Rate zeroRate(BigDecimal t) {
        if (t == null) {
            throw new IllegalArgumentException("Lookup time t must not be null.");
        }
        Point first = points.getFirst();
        Point last = points.getLast();
        if (t.compareTo(first.tenorYears()) <= 0) {
            return new Rate(first.zeroRate(), t.compareTo(first.tenorYears()) < 0);
        }
        if (t.compareTo(last.tenorYears()) >= 0) {
            return new Rate(last.zeroRate(), t.compareTo(last.tenorYears()) > 0);
        }
        for (int i = 0; i < points.size() - 1; i++) {
            Point lo = points.get(i);
            Point hi = points.get(i + 1);
            if (t.compareTo(hi.tenorYears()) <= 0) {
                BigDecimal spanTenor = hi.tenorYears().subtract(lo.tenorYears(), MC);
                BigDecimal weight = t.subtract(lo.tenorYears(), MC).divide(spanTenor, MC);
                BigDecimal rate = lo.zeroRate()
                        .add(hi.zeroRate().subtract(lo.zeroRate(), MC).multiply(weight, MC), MC);
                return new Rate(rate, false);
            }
        }
        return new Rate(last.zeroRate(), false);
    }
}
