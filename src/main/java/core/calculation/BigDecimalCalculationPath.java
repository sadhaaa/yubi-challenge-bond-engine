package core.calculation;
import core.instrument.Bond;
import core.pricing.AccruedInterestCalculator;
import core.pricing.BondPricer;
import core.pricing.PriceConversions;
import core.risk.BondRiskMeasures;
import java.math.BigDecimal;
/** Bond calculation path that delegates to the BigDecimal reference implementation. */
public final class BigDecimalCalculationPath implements BondCalculationPath {
    /** Prices with the reference path and converts only the returned value to double. */
    public double dirtyPrice(Bond b,double y){return BondPricer.price(b,BigDecimal.valueOf(y)).dirtyPrice().doubleValue();}
    /** Returns accrued interest using the reference path. */
    public double accruedInterest(Bond b){return AccruedInterestCalculator.accruedInterest(b).doubleValue();}
    /** Converts dirty to clean using the reference path. */
    public double cleanPrice(Bond b,double p){return PriceConversions.cleanPrice(b,BigDecimal.valueOf(p)).doubleValue();}
    /** Converts clean to dirty using the reference path. */
    public double dirtyPriceFromClean(Bond b,double p){return PriceConversions.dirtyPrice(b,BigDecimal.valueOf(p)).doubleValue();}
    /** Returns reference Macaulay duration. */
    public double macaulayDuration(Bond b,double y){return BondRiskMeasures.calculate(b,BigDecimal.valueOf(y)).macaulayDuration().doubleValue();}
    /** Returns reference modified duration. */
    public double modifiedDuration(Bond b,double y){return BondRiskMeasures.calculate(b,BigDecimal.valueOf(y)).modifiedDuration().doubleValue();}
    /** Returns reference periodic convexity. */
    public double convexity(Bond b,double y){return BondRiskMeasures.calculate(b,BigDecimal.valueOf(y)).convexity().doubleValue();}
    /** Returns reference DV01. */
    public double dv01(Bond b,double y){return BondRiskMeasures.calculate(b,BigDecimal.valueOf(y)).dv01().doubleValue();}
}
