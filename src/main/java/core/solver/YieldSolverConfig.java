package core.solver;
import java.math.BigDecimal;
/** Immutable controls for Newton-Raphson and its bisection fallback. */
public record YieldSolverConfig(BigDecimal tolerance, int maximumIterations, BigDecimal initialGuess,
                                BigDecimal minimumYield, BigDecimal maximumYield) {
    /** Validates positive tolerance, positive iteration bound, and an ordered yield bracket. */
    public YieldSolverConfig {
        if (tolerance == null || initialGuess == null || minimumYield == null || maximumYield == null
                || tolerance.signum() <= 0 || maximumIterations <= 0
                || minimumYield.compareTo(maximumYield) >= 0) {
            throw new IllegalArgumentException("Invalid yield solver configuration.");
        }
    }
    /** Supplies a 1e-10 price tolerance, 100 iterations, and broad default bracket. */
    public static YieldSolverConfig defaults(int frequency) {
        return new YieldSolverConfig(new BigDecimal("1e-10"), 100, new BigDecimal("0.05"),
                BigDecimal.valueOf(-frequency).add(new BigDecimal("1e-10")), new BigDecimal("10"));
    }
}
