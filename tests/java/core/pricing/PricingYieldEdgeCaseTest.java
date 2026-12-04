package core.pricing;

import static org.junit.jupiter.api.Assertions.assertTrue;

import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Covers pricing at valid yields near the low and high ends of practical scenarios. */
class PricingYieldEdgeCaseTest {

    /** Very low valid and very high yields both produce positive prices in the annual yield domain. */
    @Test
    @DisplayName("Prices remain positive at very low and very high valid yields")
    void pricesRemainPositiveAtVeryLowAndVeryHighValidYields() {
        LocalDate issueDate = LocalDate.of(2026, 1, 1);
        FixedRateBond bond = new FixedRateBond(
                new BigDecimal("100"),
                new BigDecimal("0.05"),
                CouponFrequency.ANNUAL,
                issueDate,
                LocalDate.of(2028, 1, 1),
                issueDate,
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");
        BigDecimal lowYieldPrice = BondPricer.price(bond, new BigDecimal("-0.99")).dirtyPrice();
        BigDecimal highYieldPrice = BondPricer.price(bond, new BigDecimal("1000")).dirtyPrice();

        assertTrue(lowYieldPrice.signum() > 0);
        assertTrue(highYieldPrice.signum() > 0);
        assertTrue(lowYieldPrice.compareTo(highYieldPrice) > 0);
    }
}
