package core.elasticity;
/** Immutable OLS estimates for the assumed log-log demand model. */
public record PriceElasticityResult(double alpha, double beta, double rSquared, int observationCount) {
    /** Validates finite estimates and at least two observations. */
    public PriceElasticityResult {
        if (!Double.isFinite(alpha) || !Double.isFinite(beta) || !Double.isFinite(rSquared) || observationCount < 2)
            throw new IllegalArgumentException("Invalid elasticity result.");
    }
}
