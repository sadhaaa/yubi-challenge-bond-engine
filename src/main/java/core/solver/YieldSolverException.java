package core.solver;
import core.instrument.BondEngineException;
import java.math.BigDecimal;
/** Reports a yield solve that failed to converge within its valid price bracket. */
public final class YieldSolverException extends BondEngineException {
    private final BigDecimal lastIterate;
    private final String reason;
    /** Builds an exception with last attempted yield and failure reason. */
    public YieldSolverException(BigDecimal lastIterate, String reason) {
        super("Yield solve failed at " + lastIterate + ": " + reason);
        this.lastIterate = lastIterate;
        this.reason = reason;
    }
    /** Returns the final yield iterate, when available. */
    public BigDecimal lastIterate() { return lastIterate; }
    /** Returns why neither numerical method converged. */
    public String reason() { return reason; }
}
