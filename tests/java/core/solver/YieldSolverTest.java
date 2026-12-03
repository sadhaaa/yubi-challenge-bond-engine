package core.solver;

import core.instrument.AmortizingBond;
import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import core.instrument.PrincipalRepayment;
import core.instrument.ZeroCouponBond;
import core.pricing.BondPricer;
import core.pricing.PriceConversions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests YTM solving, basis conversion, fallback, and supported bond types. */
class YieldSolverTest {
    private static final BigDecimal YIELD = new BigDecimal("0.10");
    private static final BigDecimal YIELD_TOLERANCE = new BigDecimal("1e-8");

    @Test
    @DisplayName("Newton-Raphson recovers yield from clean and dirty prices")
    void solvesCleanAndDirtyPrices() {
        FixedRateBond bond = semiannualBond(LocalDate.of(2026, 1, 1));
        BigDecimal dirtyPrice = BondPricer.price(bond, YIELD).dirtyPrice();
        BigDecimal cleanPrice = PriceConversions.cleanPrice(bond, dirtyPrice);
        YieldSolverConfig config = normalConfig();

        assertYieldWithinTolerance(YIELD, YieldSolver.solve(bond, dirtyPrice, PriceBasis.DIRTY, config).yield());
        assertYieldWithinTolerance(YIELD, YieldSolver.solve(bond, cleanPrice, PriceBasis.CLEAN, config).yield());
    }

    @Test
    @DisplayName("Bisection fallback is used when the Newton step leaves the bracket")
    void usesBisectionFallback() {
        FixedRateBond bond = semiannualBond(LocalDate.of(2026, 1, 1));
        BigDecimal price = BondPricer.price(bond, YIELD).dirtyPrice();
        YieldSolverConfig edgeConfig = new YieldSolverConfig(
                new BigDecimal("1e-9"),
                100,
                new BigDecimal("9.999999"),
                new BigDecimal("-1.9999999999"),
                new BigDecimal("10"));

        YieldSolveResult result = YieldSolver.solve(bond, price, PriceBasis.DIRTY, edgeConfig);

        assertEquals(SolverMethod.BISECTION, result.method());
        assertYieldWithinTolerance(YIELD, result.yield());
    }

    @Test
    @DisplayName("Non-convergence reports the custom solver exception")
    void reportsNonConvergence() {
        FixedRateBond bond = semiannualBond(LocalDate.of(2026, 1, 1));
        YieldSolverConfig limitedConfig = new YieldSolverConfig(
                new BigDecimal("1e-40"),
                1,
                new BigDecimal("0.9"),
                new BigDecimal("-1.9999999999"),
                new BigDecimal("10"));

        assertThrows(YieldSolverException.class,
                () -> YieldSolver.solve(bond, new BigDecimal("100"), PriceBasis.DIRTY, limitedConfig));
    }

    @Test
    @DisplayName("Solver recovers known zero-coupon and amortizing yields on both quote bases")
    void solvesZeroCouponAndAmortizingBondsOnCleanAndDirtyBases() {
        ZeroCouponBond zeroCouponBond = new ZeroCouponBond(
                new BigDecimal("1000"),
                CouponFrequency.QUARTERLY,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2028, 1, 1),
                LocalDate.of(2026, 4, 1),
                "ACT/365F",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");
        assertRecoversBothBases(zeroCouponBond, new BigDecimal("0.08"));

        AmortizingBond amortizingBond = new AmortizingBond(
                new BigDecimal("1000"),
                new BigDecimal("0.06"),
                CouponFrequency.ANNUAL,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2028, 1, 1),
                LocalDate.of(2026, 4, 1),
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY",
                List.of(
                        new PrincipalRepayment(LocalDate.of(2027, 1, 1), new BigDecimal("400")),
                        new PrincipalRepayment(LocalDate.of(2028, 1, 1), new BigDecimal("600"))));
        assertRecoversBothBases(amortizingBond, new BigDecimal("0.07"));
    }

    @Test
    @DisplayName("Annual bonds clip a configured lower bound below minus one")
    void clipsBelowMinusOneLowerBoundForAnnualBonds() {
        assertSolvesWithWideLowerBound(CouponFrequency.ANNUAL);
    }

    @Test
    @DisplayName("Semiannual bonds clip a configured lower bound below minus one")
    void clipsBelowMinusOneLowerBoundForSemiannualBonds() {
        assertSolvesWithWideLowerBound(CouponFrequency.SEMIANNUAL);
    }

    @Test
    @DisplayName("Quarterly bonds clip a configured lower bound below minus one")
    void clipsBelowMinusOneLowerBoundForQuarterlyBonds() {
        assertSolvesWithWideLowerBound(CouponFrequency.QUARTERLY);
    }

    @Test
    @DisplayName("Monthly bonds clip a configured lower bound below minus one")
    void clipsBelowMinusOneLowerBoundForMonthlyBonds() {
        assertSolvesWithWideLowerBound(CouponFrequency.MONTHLY);
    }

    @Test
    @DisplayName("A bracket entirely outside the valid yield domain throws YieldSolverException")
    void rejectsBracketOutsideYieldDomain() {
        FixedRateBond bond = fixedRateBond(CouponFrequency.ANNUAL);
        YieldSolverConfig outsideDomain = new YieldSolverConfig(
                new BigDecimal("1e-10"),
                100,
                new BigDecimal("-1.5"),
                new BigDecimal("-2"),
                new BigDecimal("-1.1"));

        YieldSolverException exception = assertThrows(YieldSolverException.class,
                () -> YieldSolver.solve(bond, new BigDecimal("100"), PriceBasis.DIRTY, outsideDomain));

        assertTrue(exception.reason().contains("does not intersect valid domain y > -f"));
    }

    /** Checks that a price generated at a known yield solves within the stated tolerance. */
    private static void assertRecoversBothBases(core.instrument.Bond bond, BigDecimal knownYield) {
        BigDecimal dirtyPrice = BondPricer.price(bond, knownYield).dirtyPrice();
        BigDecimal cleanPrice = PriceConversions.cleanPrice(bond, dirtyPrice);

        assertYieldWithinTolerance(knownYield,
                YieldSolver.solve(bond, dirtyPrice, PriceBasis.DIRTY, normalConfig()).yield());
        assertYieldWithinTolerance(knownYield,
                YieldSolver.solve(bond, cleanPrice, PriceBasis.CLEAN, normalConfig()).yield());
    }

    /** Recovers the known yield from clean and dirty prices using the existing -1.9999999999 lower bound. */
    private static void assertSolvesWithWideLowerBound(CouponFrequency frequency) {
        FixedRateBond bond = fixedRateBond(frequency);
        BigDecimal knownYield = new BigDecimal("0.08");
        BigDecimal dirtyPrice = BondPricer.price(bond, knownYield).dirtyPrice();
        BigDecimal cleanPrice = PriceConversions.cleanPrice(bond, dirtyPrice);
        YieldSolverConfig config = normalConfig();

        assertYieldWithinTolerance(knownYield,
                YieldSolver.solve(bond, dirtyPrice, PriceBasis.DIRTY, config).yield());
        assertYieldWithinTolerance(knownYield,
                YieldSolver.solve(bond, cleanPrice, PriceBasis.CLEAN, config).yield());
    }

    /** Builds a two-year fixed-rate bond with the requested coupon frequency. */
    private static FixedRateBond fixedRateBond(CouponFrequency frequency) {
        return new FixedRateBond(
                new BigDecimal("1000"),
                new BigDecimal("0.05"),
                frequency,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2028, 1, 1),
                LocalDate.of(2026, 1, 1),
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");
    }

    /** Asserts an absolute yield difference no greater than 1e-8. */
    private static void assertYieldWithinTolerance(BigDecimal expected, BigDecimal actual) {
        assertTrue(expected.subtract(actual).abs().compareTo(YIELD_TOLERANCE) <= 0,
                () -> "Expected yield " + expected + " but got " + actual);
    }

    /** Creates the solver bracket and starting guess used in the regular convergence tests. */
    private static YieldSolverConfig normalConfig() {
        return new YieldSolverConfig(
                new BigDecimal("1e-10"),
                100,
                new BigDecimal("0.04"),
                new BigDecimal("-1.9999999999"),
                new BigDecimal("10"));
    }

    /** Builds a semiannual bond for the solver convergence and fallback cases. */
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
