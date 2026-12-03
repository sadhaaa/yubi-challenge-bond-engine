package core.solver;
import java.math.BigDecimal;
/** Immutable yield solution with convergence method and total iteration count. */
public record YieldSolveResult(BigDecimal yield, SolverMethod method, int iterations) {
    /** Requires a non-null yield and method and a positive iteration count. */
    public YieldSolveResult {
        if (yield == null || method == null || iterations <= 0) throw new IllegalArgumentException("Invalid solver result.");
    }
}
