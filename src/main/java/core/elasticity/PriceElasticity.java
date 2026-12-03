package core.elasticity;
/**
 * Isolated OLS estimator for assumed formulation ln(Q)=alpha+beta*ln(P).
 * This is one demand-model assumption, not a universal financial definition of elasticity.
 * Inputs must be equal-length parallel arrays of at least two strictly positive finite
 * prices and quantities; prices must not all be identical.
 */
public final class PriceElasticity {
    private PriceElasticity() {}
    /**
     * Fits the log-log model by ordinary least squares.
     * @param prices strictly positive price observations
     * @param quantities corresponding strictly positive quantity observations
     * @return alpha, price elasticity beta, R-squared and count
     * @throws IllegalArgumentException for invalid or degenerate data
     */
    public static PriceElasticityResult fit(double[] prices, double[] quantities) {
        if (prices == null || quantities == null || prices.length != quantities.length || prices.length < 2)
            throw new IllegalArgumentException("At least two parallel observations are required.");
        int n = prices.length;
        double[] x = new double[n], y = new double[n];
        double sx=0, sy=0;
        for(int i=0;i<n;i++) {
            if (!Double.isFinite(prices[i]) || !Double.isFinite(quantities[i]) || prices[i] <= 0 || quantities[i] <= 0)
                throw new IllegalArgumentException("All prices and quantities must be finite and strictly positive.");
            x[i]=Math.log(prices[i]); y[i]=Math.log(quantities[i]); sx+=x[i]; sy+=y[i];
        }
        double mx=sx/n, my=sy/n, xx=0, xy=0, yy=0;
        for(int i=0;i<n;i++){double dx=x[i]-mx, dy=y[i]-my; xx+=dx*dx; xy+=dx*dy; yy+=dy*dy;}
        if (xx == 0) throw new IllegalArgumentException("Prices must not all be identical.");
        double beta=xy/xx, alpha=my-beta*mx;
        double r2= yy == 0 ? 1 : (xy*xy)/(xx*yy);
        return new PriceElasticityResult(alpha,beta,Math.max(0,Math.min(1,r2)),n);
    }
}
