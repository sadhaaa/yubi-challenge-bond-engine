package core.risk;
import core.instrument.Bond;
import core.instrument.InvalidBondException;
import core.pricing.BondPricer;
import core.pricing.DiscountedCashFlow;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;
/**
 * Stateless risk calculations sharing {@link BondPricer}'s discounted cash flows.
 * Convexity uses periodic compounding: sum(PV_k*n_k*(n_k+1)/(f^2*(1+y/f)^2))/dirtyPrice.
 */
public final class BondRiskMeasures {
    private static final MathContext MC = MathContext.DECIMAL128;
    private BondRiskMeasures() {}
    /**
     * Computes Macaulay duration = sum(PV*timeYears)/dirtyPrice, modified duration =
     * Macaulay/(1+y/f), convexity per the class formula, and DV01 = modified*dirtyPrice*0.0001.
     * @param bond bond instrument
     * @param yield annual nominal yield
     * @return immutable risk result
     */
    public static BondRiskResult calculate(Bond bond, BigDecimal yield) {
        if (bond == null || yield == null) throw new InvalidBondException("bond and yield must not be null.");
        List<DiscountedCashFlow> flows = BondPricer.discountedCashFlows(bond, yield);
        BigDecimal price = flows.stream().map(DiscountedCashFlow::presentValue).reduce(BigDecimal.ZERO,(a,b)->a.add(b,MC));
        BigDecimal weighted = flows.stream().map(x->x.presentValue().multiply(x.timeYears(),MC)).reduce(BigDecimal.ZERO,(a,b)->a.add(b,MC));
        BigDecimal macaulay=weighted.divide(price,MC), f=BigDecimal.valueOf(bond.frequency().periodsPerYear());
        BigDecimal base=BigDecimal.ONE.add(yield.divide(f,MC),MC), modified=macaulay.divide(base,MC);
        BigDecimal denom=f.multiply(f,MC).multiply(base.multiply(base,MC),MC);
        BigDecimal sum=flows.stream().map(x->{BigDecimal n=x.periodExponent();return x.presentValue().multiply(n.multiply(n.add(BigDecimal.ONE),MC),MC).divide(denom,MC);}).reduce(BigDecimal.ZERO,(a,b)->a.add(b,MC));
        BigDecimal convexity=sum.divide(price,MC), dv01=modified.multiply(price,MC).multiply(new BigDecimal("0.0001"),MC);
        return new BondRiskResult(macaulay,modified,convexity,dv01);
    }
}
