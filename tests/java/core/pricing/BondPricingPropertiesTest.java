package core.pricing;

import core.calculation.BigDecimalCalculationPath;
import core.calculation.CalculationPathAgreement;
import core.calculation.DoubleCalculationPath;
import core.instrument.AmortizingBond;
import core.instrument.Bond;
import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import core.instrument.PrincipalRepayment;
import core.instrument.ZeroCouponBond;
import core.schedule.CouponSchedule;
import core.schedule.ScheduleGenerator;
import core.solver.PriceBasis;
import core.solver.YieldSolver;
import core.solver.YieldSolverConfig;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Provide;
import net.jqwik.api.Property;
import net.jqwik.api.Label;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Property checks for generated valid bonds and core bond-engine invariants. */
class BondPricingPropertiesTest {
    private static final BigDecimal FACE_VALUE = new BigDecimal("100");
    private static final BigDecimal LOW_YIELD = new BigDecimal("0.02");
    private static final BigDecimal HIGH_YIELD = new BigDecimal("0.15");
    private static final BigDecimal ROUND_TRIP_YIELD = new BigDecimal("0.06");
    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 1, 1);

    /** Generates valid fixed-rate, zero-coupon, and annual amortizing bonds with aligned schedules. */
    @Provide
    Arbitrary<Bond> validBonds() {
        Arbitrary<Integer> termYears = Arbitraries.integers().between(1, 5);
        Arbitrary<BigDecimal> couponRates = Arbitraries.bigDecimals()
                .between(new BigDecimal("0.00"), new BigDecimal("0.12"))
                .ofScale(4);
        Arbitrary<CouponFrequency> frequencies = Arbitraries.of(
                CouponFrequency.ANNUAL,
                CouponFrequency.SEMIANNUAL,
                CouponFrequency.QUARTERLY,
                CouponFrequency.MONTHLY);

        Arbitrary<Bond> fixedRateBonds = Combinators.combine(termYears, couponRates, frequencies)
                .as(this::fixedRateBond);
        Arbitrary<Bond> zeroCouponBonds = Combinators.combine(termYears, frequencies)
                .as(this::zeroCouponBond);
        Arbitrary<Bond> amortizingBonds = Combinators.combine(termYears, couponRates)
                .as(this::amortizingBond);

        return Arbitraries.oneOf(fixedRateBonds, zeroCouponBonds, amortizingBonds);
    }

    /** A higher valid yield never increases dirty price for a generated bond. */
    @Property(tries = 40)
    @Label("Higher yield never raises generated bond price")
    void higherYieldNeverRaisesDirtyPrice(@ForAll("validBonds") Bond bond) {
        BigDecimal lowPrice = BondPricer.price(bond, LOW_YIELD).dirtyPrice();
        BigDecimal highPrice = BondPricer.price(bond, HIGH_YIELD).dirtyPrice();

        assertTrue(highPrice.compareTo(lowPrice) <= 0);
    }

    /** Generated bonds have positive dirty prices at a valid positive yield. */
    @Property(tries = 40)
    @Label("Generated bond price stays positive")
    void generatedBondPriceIsPositive(@ForAll("validBonds") Bond bond) {
        BigDecimal dirtyPrice = BondPricer.price(bond, ROUND_TRIP_YIELD).dirtyPrice();

        assertTrue(dirtyPrice.signum() > 0);
    }

    /** Pricing a generated bond and solving its dirty price reprices within configured solver tolerance. */
    @Property(tries = 40)
    @Label("Generated bond price to yield round trip holds")
    void generatedBondPriceYieldRoundTripHolds(@ForAll("validBonds") Bond bond) {
        YieldSolverConfig config = YieldSolverConfig.defaults(bond.frequency().periodsPerYear());
        BigDecimal originalPrice = BondPricer.price(bond, ROUND_TRIP_YIELD).dirtyPrice();
        BigDecimal recoveredYield = YieldSolver.solve(bond, originalPrice, PriceBasis.DIRTY, config).yield();
        BigDecimal repriced = BondPricer.price(bond, recoveredYield).dirtyPrice();

        assertTrue(originalPrice.subtract(repriced).abs().compareTo(config.tolerance()) <= 0);
    }

    /** The double calculation path agrees with the BigDecimal path within its documented tolerance. */
    @Property(tries = 40)
    @Label("Generated bond double price matches BigDecimal price within tolerance")
    void generatedBondDoublePathMatchesBigDecimalPath(@ForAll("validBonds") Bond bond) {
        double yield = ROUND_TRIP_YIELD.doubleValue();
        double referencePrice = new BigDecimalCalculationPath().dirtyPrice(bond, yield);
        double doublePrice = new DoubleCalculationPath().dirtyPrice(bond, yield);

        assertEquals(referencePrice, doublePrice, CalculationPathAgreement.ABSOLUTE_TOLERANCE);
    }

    /** Generated coupon schedules are strictly increasing and terminate at the adjusted maturity date. */
    @Property(tries = 40)
    @Label("Generated schedule dates increase and end at adjusted maturity")
    void generatedScheduleIsStrictlyIncreasingAndEndsAtAdjustedMaturity(@ForAll("validBonds") Bond bond) {
        CouponSchedule schedule = ScheduleGenerator.generate(bond);
        List<LocalDate> dates = schedule.dates();

        for (int index = 1; index < dates.size(); index++) {
            assertTrue(dates.get(index).isAfter(dates.get(index - 1)));
        }

        assertEquals(bond.maturityDate(), dates.getLast());
    }

    private Bond fixedRateBond(int termYears, BigDecimal couponRate, CouponFrequency frequency) {
        return new FixedRateBond(
                FACE_VALUE,
                couponRate,
                frequency,
                ISSUE_DATE,
                ISSUE_DATE.plusYears(termYears),
                ISSUE_DATE,
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");
    }

    private Bond zeroCouponBond(int termYears, CouponFrequency frequency) {
        return new ZeroCouponBond(
                FACE_VALUE,
                frequency,
                ISSUE_DATE,
                ISSUE_DATE.plusYears(termYears),
                ISSUE_DATE,
                "ACT/365F",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");
    }

    private Bond amortizingBond(int termYears, BigDecimal couponRate) {
        BigDecimal installment = FACE_VALUE.divide(BigDecimal.valueOf(termYears), 2, RoundingMode.DOWN);
        BigDecimal remainingPrincipal = FACE_VALUE;
        List<PrincipalRepayment> repayments = new ArrayList<>();

        for (int year = 1; year <= termYears; year++) {
            BigDecimal repayment = year == termYears ? remainingPrincipal : installment;
            repayments.add(new PrincipalRepayment(ISSUE_DATE.plusYears(year), repayment));
            remainingPrincipal = remainingPrincipal.subtract(repayment);
        }

        return new AmortizingBond(
                FACE_VALUE,
                couponRate,
                CouponFrequency.ANNUAL,
                ISSUE_DATE,
                ISSUE_DATE.plusYears(termYears),
                ISSUE_DATE,
                "30E/360",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY",
                repayments);
    }
}