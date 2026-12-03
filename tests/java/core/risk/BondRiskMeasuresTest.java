package core.risk;

import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import core.pricing.BondPricer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests analytical bond risk measures and their finite-difference checks. */
class BondRiskMeasuresTest {
    private static final BigDecimal YIELD = new BigDecimal("0.10");
    private static final BigDecimal BUMP = new BigDecimal("0.0001");
    private static final double HAND_DERIVED_TOLERANCE = 5e-7;
    private static final double FINITE_DIFFERENCE_TOLERANCE = 5e-6;

    @Test
    @DisplayName("Single cash-flow duration, convexity, and DV01 match hand derivations")
    void riskMatchesSingleCashFlowDerivation() {
        FixedRateBond bond = annualBond(
                new BigDecimal("100"),
                new BigDecimal("0.10"),
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2027, 1, 1));

        BondRiskResult result = BondRiskMeasures.calculate(bond, YIELD);

        assertEquals(1.0, result.macaulayDuration().doubleValue(), 1e-12);
        assertEquals(1.0 / 1.1, result.modifiedDuration().doubleValue(), 1e-12);
        assertEquals(2.0 / (1.1 * 1.1), result.convexity().doubleValue(), 1e-12);
        assertEquals(0.01 / 1.1, result.dv01().doubleValue(), 1e-12);
        assertFiniteDifferenceModifiedDuration(bond, result.modifiedDuration().doubleValue(), 1e-7);
    }

    @Test
    @DisplayName("Multi-cash-flow risk measures match the supplied hand-derived values")
    void riskMatchesTwoYearHandDerivation() {
        FixedRateBond bond = annualBond(
                new BigDecimal("100"),
                new BigDecimal("0.10"),
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2028, 1, 1));

        BigDecimal dirtyPrice = BondPricer.price(bond, YIELD).dirtyPrice();
        BondRiskResult result = BondRiskMeasures.calculate(bond, YIELD);

        assertEquals(100.0, dirtyPrice.doubleValue(), 1e-10);
        assertEquals(1.909091, result.macaulayDuration().doubleValue(), HAND_DERIVED_TOLERANCE);
        assertEquals(1.735537, result.modifiedDuration().doubleValue(), HAND_DERIVED_TOLERANCE);
        assertEquals(4.658152, result.convexity().doubleValue(), HAND_DERIVED_TOLERANCE);
        assertEquals(0.01735537, result.dv01().doubleValue(), 5e-9);
    }

    @Test
    @DisplayName("Multi-cash-flow risk measures agree with yield-bump differences")
    void riskMatchesFiniteDifferencesForTwoYearBond() {
        FixedRateBond bond = annualBond(
                new BigDecimal("100"),
                new BigDecimal("0.10"),
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2028, 1, 1));
        BondRiskResult result = BondRiskMeasures.calculate(bond, YIELD);
        double price = BondPricer.price(bond, YIELD).dirtyPrice().doubleValue();
        double priceUp = BondPricer.price(bond, YIELD.add(BUMP)).dirtyPrice().doubleValue();
        double priceDown = BondPricer.price(bond, YIELD.subtract(BUMP)).dirtyPrice().doubleValue();

        double finiteDifferenceModified = -(priceUp - priceDown)
                / (2.0 * BUMP.doubleValue() * price);
        double finiteDifferenceConvexity = (priceUp + priceDown - 2.0 * price)
                / (price * Math.pow(BUMP.doubleValue(), 2));
        double finiteDifferenceDv01 = (priceDown - priceUp) / 2.0;

        assertEquals(result.modifiedDuration().doubleValue(), finiteDifferenceModified,
                FINITE_DIFFERENCE_TOLERANCE);
        assertEquals(result.convexity().doubleValue(), finiteDifferenceConvexity,
                FINITE_DIFFERENCE_TOLERANCE);
        assertEquals(result.dv01().doubleValue(), finiteDifferenceDv01,
                FINITE_DIFFERENCE_TOLERANCE);
    }

    /** Uses central price differences with the stated annual yield bump. */
    private static void assertFiniteDifferenceModifiedDuration(
            FixedRateBond bond, double modifiedDuration, double tolerance) {
        double price = BondPricer.price(bond, YIELD).dirtyPrice().doubleValue();
        double priceUp = BondPricer.price(bond, YIELD.add(BUMP)).dirtyPrice().doubleValue();
        double priceDown = BondPricer.price(bond, YIELD.subtract(BUMP)).dirtyPrice().doubleValue();
        double finiteDifference = -(priceUp - priceDown)
                / (2.0 * BUMP.doubleValue() * price);

        assertEquals(modifiedDuration, finiteDifference, tolerance);
    }

    /** Constructs an annual fixed-rate bond with the given notional and dates. */
    private static FixedRateBond annualBond(
            BigDecimal faceValue, BigDecimal couponRate, LocalDate issueDate, LocalDate maturityDate) {
        return new FixedRateBond(
                faceValue,
                couponRate,
                CouponFrequency.ANNUAL,
                issueDate,
                maturityDate,
                issueDate,
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");
    }
}
