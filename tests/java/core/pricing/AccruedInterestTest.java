package core.pricing;

import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests accrued interest and clean/dirty price conversions. */
class AccruedInterestTest {

    @Test
    @DisplayName("Accrued interest and clean/dirty conversion agree, including coupon date")
    void accruedInterestAndCleanDirtyRelationship() {
        FixedRateBond midPeriodBond = semiannualBond(LocalDate.of(2026, 4, 1));
        BigDecimal accruedInterest = AccruedInterestCalculator.accruedInterest(midPeriodBond);
        BigDecimal cleanPrice = new BigDecimal("980");
        BigDecimal dirtyPrice = PriceConversions.dirtyPrice(midPeriodBond, cleanPrice);

        assertEquals(15.0, accruedInterest.doubleValue(), 1e-12);
        assertEquals(0, new BigDecimal("995").compareTo(dirtyPrice));
        assertEquals(0, cleanPrice.compareTo(PriceConversions.cleanPrice(midPeriodBond, dirtyPrice)));
        assertEquals(0, AccruedInterestCalculator
                .accruedInterest(semiannualBond(LocalDate.of(2026, 7, 1)))
                .compareTo(BigDecimal.ZERO));
    }

    /** Builds the semiannual bond used in the accrued-interest examples. */
    private static FixedRateBond semiannualBond(LocalDate settlementDate) {
        return new FixedRateBond(
                new BigDecimal("1000"),
                new BigDecimal("0.06"),
                CouponFrequency.SEMIANNUAL,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2028, 1, 1),
                settlementDate,
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");
    }
}
