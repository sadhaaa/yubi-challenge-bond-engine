package core.calculation;
import core.instrument.Bond;
/** Common pricing surface for reference and fast implementations, with annual nominal decimal yield. */
public interface BondCalculationPath {
    /** Returns dirty present value. */ double dirtyPrice(Bond bond, double yield);
    /** Returns accrued coupon interest. */ double accruedInterest(Bond bond);
    /** Returns clean price = dirty price - accrued interest. */ double cleanPrice(Bond bond, double dirtyPrice);
    /** Returns dirty price = clean price + accrued interest. */ double dirtyPriceFromClean(Bond bond, double cleanPrice);
    /** Returns Macaulay duration = PV-weighted receipt time in years. */ double macaulayDuration(Bond bond, double yield);
    /** Returns modified duration = Macaulay duration/(1+yield/f). */ double modifiedDuration(Bond bond, double yield);
    /** Returns convexity under periodic compounding at the bond frequency. */ double convexity(Bond bond, double yield);
    /** Returns DV01 = modified duration*dirty price*0.0001. */ double dv01(Bond bond, double yield);
}
