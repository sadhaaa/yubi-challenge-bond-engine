package core.curve;

import core.solver.SolverMethod;
import java.math.BigDecimal;

/** Immutable z-spread solution with convergence method and total iteration count. */
public record ZSpreadSolveResult(BigDecimal zSpread, SolverMethod method, int iterations) {
    /** Requires a non-null spread and method and a positive iteration count. */
    public ZSpreadSolveResult {
        if (zSpread == null || method == null || iterations <= 0) {
            throw new IllegalArgumentException("Invalid z-spread solver result.");
        }
    }
}
