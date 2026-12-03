package core.pricing;

import core.instrument.Bond;
import core.instrument.InvalidBondException;
import java.math.BigDecimal;

/** Stateless conversions between a bond's dirty and clean price. */
public final class PriceConversions {
    private PriceConversions() {}

    /**
     * Computes clean price as dirty price minus accrued interest.
     * @param bond bond used to determine accrued interest
     * @param dirtyPrice present value including accrued interest
     * @return clean price
     */
    public static BigDecimal cleanPrice(Bond bond, BigDecimal dirtyPrice) {
        require(bond, dirtyPrice);
        return dirtyPrice.subtract(AccruedInterestCalculator.accruedInterest(bond));
    }

    /**
     * Computes dirty price as clean price plus accrued interest.
     * @param bond bond used to determine accrued interest
     * @param cleanPrice quotation excluding accrued interest
     * @return dirty price
     */
    public static BigDecimal dirtyPrice(Bond bond, BigDecimal cleanPrice) {
        require(bond, cleanPrice);
        return cleanPrice.add(AccruedInterestCalculator.accruedInterest(bond));
    }

    private static void require(Bond bond, BigDecimal price) {
        if (bond == null || price == null) throw new InvalidBondException("bond and price must not be null.");
    }
}
