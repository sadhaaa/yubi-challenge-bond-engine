package core.pricing;

import core.instrument.AmortizingBond;
import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import core.instrument.InvalidBondException;
import core.instrument.PrincipalRepayment;
import core.instrument.StubConvention;
import core.instrument.ZeroCouponBond;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for {@link BondPricer} and {@link BigDecimalMath}.
 */
class BondPricerTest {

    private static final MathContext MC = MathContext.DECIMAL128;

    @Test
    void pricesWorkedExampleAnnualTwoYearBondAtEightPercent() {
        // Face = 1000, coupon = 10%, 2 years, annual, yield = 8%, settlement on issue date.
        // Expected: 100 / 1.08 + 1100 / 1.08^2 = 1035.665294924554... -> 1035.67
        FixedRateBond bond = new FixedRateBond(
                new BigDecimal("1000"),
                new BigDecimal("0.10"),
                CouponFrequency.ANNUAL,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2028, 1, 1),
                LocalDate.of(2026, 1, 1),
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");

        BondPriceResult result = BondPricer.price(bond, new BigDecimal("0.08"));
        assertEquals(2, result.remainingCashFlowCount());
        assertEquals(0, BigDecimal.ONE.compareTo(result.periodFractionRemaining()));
        assertEquals(new BigDecimal("1035.67"),
                result.dirtyPrice().setScale(2, RoundingMode.HALF_UP));

        BigDecimal handExact = new BigDecimal("100").divide(new BigDecimal("1.08"), MC)
                .add(new BigDecimal("1100").divide(new BigDecimal("1.08").pow(2, MC), MC), MC);
        assertClose(handExact, result.dirtyPrice());
    }

    @Test
    void pricesZeroCouponBondOnIssueAndMidPeriod() {
        // 3y zero coupon: 1000 / 1.08^3 = 793.832241023407... -> 793.83
        ZeroCouponBond onIssue = new ZeroCouponBond(
                new BigDecimal("1000"),
                CouponFrequency.ANNUAL,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2029, 1, 1),
                LocalDate.of(2026, 1, 1),
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");

        BondPriceResult res = BondPricer.price(onIssue, new BigDecimal("0.08"));
        assertEquals(1, res.remainingCashFlowCount());
        assertEquals(new BigDecimal("793.83"),
                res.dirtyPrice().setScale(2, RoundingMode.HALF_UP));

        // 1.5y remaining (2027-07-01 to 2029-01-01 under 30/360US = 540/360 = 1.5 years)
        // Expected: 1000 / (1.08 * sqrt(1.08))
        ZeroCouponBond mid = new ZeroCouponBond(
                new BigDecimal("1000"),
                CouponFrequency.ANNUAL,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2029, 1, 1),
                LocalDate.of(2027, 7, 1),
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");

        BigDecimal factor = new BigDecimal("1.08").multiply(new BigDecimal("1.08").sqrt(MC), MC);
        BigDecimal expectedMid = new BigDecimal("1000").divide(factor, MC);
        assertClose(expectedMid, BondPricer.price(mid, new BigDecimal("0.08")).dirtyPrice());
    }

    @Test
    void pricesSemiannualBondOnIssueMidPeriodAndCouponDate() {
        LocalDate issue = LocalDate.of(2026, 1, 1);
        LocalDate maturity = LocalDate.of(2028, 1, 1);

        // On issue: 30/1.04 + 30/1.04^2 + 30/1.04^3 + 1030/1.04^4
        FixedRateBond onIssue = new FixedRateBond(
                new BigDecimal("1000"), new BigDecimal("0.06"), CouponFrequency.SEMIANNUAL,
                issue, maturity, issue, "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY");

        BigDecimal base = new BigDecimal("1.04");
        BigDecimal expectedOnIssue = new BigDecimal("30").divide(base, MC)
                .add(new BigDecimal("30").divide(base.pow(2, MC), MC), MC)
                .add(new BigDecimal("30").divide(base.pow(3, MC), MC), MC)
                .add(new BigDecimal("1030").divide(base.pow(4, MC), MC), MC);
        assertClose(expectedOnIssue, BondPricer.price(onIssue, new BigDecimal("0.08")).dirtyPrice());

        // Mid-period (2026-04-01): w = 90/180 = 0.5 -> dirty price = expectedOnIssue * sqrt(1.04)
        FixedRateBond midPeriod = new FixedRateBond(
                new BigDecimal("1000"), new BigDecimal("0.06"), CouponFrequency.SEMIANNUAL,
                issue, maturity, LocalDate.of(2026, 4, 1),
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY");
        BondPriceResult midResult = BondPricer.price(midPeriod, new BigDecimal("0.08"));
        assertClose(new BigDecimal("0.5"), midResult.periodFractionRemaining());
        assertClose(expectedOnIssue.multiply(base.sqrt(MC), MC), midResult.dirtyPrice());

        // Settling on first coupon date (2026-07-01): first coupon excluded -> 3 remaining cash flows
        FixedRateBond onCoupon = new FixedRateBond(
                new BigDecimal("1000"), new BigDecimal("0.06"), CouponFrequency.SEMIANNUAL,
                issue, maturity, LocalDate.of(2026, 7, 1),
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY");
        BondPriceResult onCouponRes = BondPricer.price(onCoupon, new BigDecimal("0.08"));
        assertEquals(3, onCouponRes.remainingCashFlowCount());
        BigDecimal expectedThree = new BigDecimal("30").divide(base, MC)
                .add(new BigDecimal("30").divide(base.pow(2, MC), MC), MC)
                .add(new BigDecimal("1030").divide(base.pow(3, MC), MC), MC);
        assertClose(expectedThree, onCouponRes.dirtyPrice());
    }

    @Test
    void pricesEndOfMonthLeapYearSemiannualBond() {
        // 2027-08-31 to 2029-08-31 with EOM=true crosses 2028-02-29 and 2029-02-28.
        // Under 30/360US:
        // P1 (2027-08-31..2028-02-29) = 179/360 -> CF1 = 1000*0.06*179/360
        // P2 (2028-02-29..2028-08-31) = 180/360 -> CF2 = 30
        // P3 (2028-08-31..2029-02-28) = 178/360 -> CF3 = 1000*0.06*178/360
        // P4 (2029-02-28..2029-08-31) = 180/360 -> CF4 = 1030.
        // Cumulative T values are 179/360, 359/360, 537/360, and 717/360 years.
        // Discount exponents are frequency * T, not integer coupon-period indices.
        FixedRateBond bond = new FixedRateBond(
                new BigDecimal("1000"),
                new BigDecimal("0.06"),
                CouponFrequency.SEMIANNUAL,
                LocalDate.of(2027, 8, 31),
                LocalDate.of(2029, 8, 31),
                LocalDate.of(2027, 8, 31),
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY",
                true,
                StubConvention.SHORT_FIRST);

        BigDecimal base = new BigDecimal("1.04");
        BigDecimal cf1 = new BigDecimal("60").multiply(new BigDecimal("179"), MC).divide(new BigDecimal("360"), MC);
        BigDecimal cf2 = new BigDecimal("30");
        BigDecimal cf3 = new BigDecimal("60").multiply(new BigDecimal("178"), MC).divide(new BigDecimal("360"), MC);
        BigDecimal cf4 = new BigDecimal("1030");

        BigDecimal[] cashFlows = {cf1, cf2, cf3, cf4};
        int[] periodDayCounts = {179, 180, 178, 180};
        BigDecimal cumulativeDayCount = BigDecimal.ZERO;
        BigDecimal expected = BigDecimal.ZERO;

        for (int index = 0; index < cashFlows.length; index++) {
            cumulativeDayCount = cumulativeDayCount.add(BigDecimal.valueOf(periodDayCounts[index]), MC);
            BigDecimal exponent = cumulativeDayCount.multiply(BigDecimal.valueOf(2), MC)
                    .divide(new BigDecimal("360"), MC);
            BigDecimal discountFactor = BigDecimalMath.pow(base, exponent, MC);
            expected = expected.add(cashFlows[index].divide(discountFactor, MC), MC);
        }

        assertClose(expected, BondPricer.price(bond, new BigDecimal("0.08")).dirtyPrice());
    }

    @Test
    void pricesAmortizingBondAndRejectsInvalidYield() {
        // CF1 = 500 at Y1, CF2 = 660 at Y2 -> 500/1.08 + 660/1.08^2
        AmortizingBond amortizing = new AmortizingBond(
                new BigDecimal("1000"),
                new BigDecimal("0.10"),
                CouponFrequency.ANNUAL,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2028, 1, 1),
                LocalDate.of(2026, 1, 1),
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY",
                List.of(
                        new PrincipalRepayment(LocalDate.of(2027, 1, 1), new BigDecimal("400")),
                        new PrincipalRepayment(LocalDate.of(2028, 1, 1), new BigDecimal("600"))));

        BigDecimal expected = new BigDecimal("500").divide(new BigDecimal("1.08"), MC)
                .add(new BigDecimal("660").divide(new BigDecimal("1.08").pow(2, MC), MC), MC);
        assertClose(expected, BondPricer.price(amortizing, new BigDecimal("0.08")).dirtyPrice());

        assertThrows(InvalidBondException.class,
                () -> BondPricer.price(amortizing, new BigDecimal("-1.0")));
    }

    private static void assertClose(BigDecimal expected, BigDecimal actual) {
        BigDecimal diff = expected.subtract(actual).abs();
        assertEquals(0, diff.compareTo(new BigDecimal("1e-10")) <= 0 ? 0 : 1,
                "Expected " + expected + " but got " + actual);
    }
}
