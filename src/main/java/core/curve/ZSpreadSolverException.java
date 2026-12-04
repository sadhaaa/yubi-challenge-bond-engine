package core.curve;

import core.instrument.BondEngineException;
import java.math.BigDecimal;

/** Reports a z-spread solve that failed to converge within its valid spread bracket. */
public final class ZSpreadSolverException extends BondEngineException {
    private final BigDecimal lastIterate;
    private final String reason;

    /** Builds an exception with the last attempted spread and failure reason. */
    public ZSpreadSolverException(BigDecimal lastIterate, String reason) {
        super("Z-spread solve failed at " + lastIterate + ": " + reason);
        this.lastIterate = lastIterate;
        this.reason = reason;
    }

    /** Returns the final spread iterate, when available. */
    public BigDecimal lastIterate() {
        return lastIterate;
    }

    /** Returns why neither numerical method converged. */
    public String reason() {
        return reason;
    }
}
