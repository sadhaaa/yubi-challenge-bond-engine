package core.risk;
import java.math.BigDecimal;
/** Immutable bond risk outputs calculated from discounted future cash flows. */
public record BondRiskResult(BigDecimal macaulayDuration, BigDecimal modifiedDuration, BigDecimal convexity, BigDecimal dv01) {
    /** Requires all risk values to be non-null. */
    public BondRiskResult {
        if (macaulayDuration == null || modifiedDuration == null || convexity == null || dv01 == null) throw new IllegalArgumentException("Risk values must not be null.");
    }
}
