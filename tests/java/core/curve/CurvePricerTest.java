package core.curve;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import core.pricing.BondPricer;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests curve pricing parity with the reference pricer, monotonicity and the extrapolation flag. */
class CurvePricerTest {

    private static final BigDecimal FLAT_TOLERANCE = new BigDecimal("1e-12");
    private static final BigDecimal RATE = new BigDecimal("0.05");

    @Test
    @DisplayName("Flat curve with zero spread equals the reference price for frequencies 1, 2, 4, 12")
    void flatCurveWithZeroSpreadMatchesReferencePrice() {
        for (CouponFrequency frequency : CouponFrequency.values()) {
            FixedRateBond bond = bond(frequency);
            ZeroCurve flat = new ZeroCurve(List.of(
                    new ZeroCurve.Point(new BigDecimal("0.25"), RATE),
                    new ZeroCurve.Point(new BigDecimal("40"), RATE)));

            BigDecimal expected = BondPricer.price(bond, RATE).dirtyPrice();
            BigDecimal actual = CurvePricer.dirtyPrice(bond, flat, BigDecimal.ZERO);

            assertTrue(expected.subtract(actual).abs().compareTo(FLAT_TOLERANCE) <= 0,
                    () -> "Frequency " + frequency + ": expected " + expected + " but got " + actual);
        }
    }

    @Test
    @DisplayName("Dirty price strictly decreases as the spread rises")
    void dirtyPriceStrictlyDecreasesAsSpreadRises() {
        FixedRateBond bond = bond(CouponFrequency.ANNUAL);
        ZeroCurve curve = upwardCurve();

        BigDecimal atZero = CurvePricer.dirtyPrice(bond, curve, new BigDecimal("0.00"));
        BigDecimal atOne = CurvePricer.dirtyPrice(bond, curve, new BigDecimal("0.01"));
        BigDecimal atTwo = CurvePricer.dirtyPrice(bond, curve, new BigDecimal("0.02"));

        assertTrue(atZero.compareTo(atOne) > 0, () -> "price(0) " + atZero + " should exceed price(0.01) " + atOne);
        assertTrue(atOne.compareTo(atTwo) > 0, () -> "price(0.01) " + atOne + " should exceed price(0.02) " + atTwo);
    }

    @Test
    @DisplayName("Extrapolation flag is true only when a cash-flow time falls outside the curve range")
    void extrapolationFlagReflectsCurveCoverage() {
        FixedRateBond bond = bond(CouponFrequency.ANNUAL);

        ZeroCurve spanning = new ZeroCurve(List.of(
                new ZeroCurve.Point(new BigDecimal("0.25"), new BigDecimal("0.04")),
                new ZeroCurve.Point(new BigDecimal("40"), new BigDecimal("0.05"))));
        assertFalse(CurvePricer.price(bond, spanning, BigDecimal.ZERO).extrapolated(),
                "A curve covering every cash-flow time must not report extrapolation");

        ZeroCurve narrow = new ZeroCurve(List.of(
                new ZeroCurve.Point(new BigDecimal("0.25"), new BigDecimal("0.04")),
                new ZeroCurve.Point(new BigDecimal("1.5"), new BigDecimal("0.05"))));
        assertTrue(CurvePricer.price(bond, narrow, BigDecimal.ZERO).extrapolated(),
                "A curve ending before the final cash flow must report extrapolation");
    }

    private static ZeroCurve upwardCurve() {
        return new ZeroCurve(List.of(
                new ZeroCurve.Point(new BigDecimal("0.25"), new BigDecimal("0.030")),
                new ZeroCurve.Point(new BigDecimal("1.0"), new BigDecimal("0.035")),
                new ZeroCurve.Point(new BigDecimal("2.0"), new BigDecimal("0.040")),
                new ZeroCurve.Point(new BigDecimal("40"), new BigDecimal("0.050"))));
    }

    private static FixedRateBond bond(CouponFrequency frequency) {
        return new FixedRateBond(
                new BigDecimal("100"),
                new BigDecimal("0.05"),
                frequency,
                LocalDate.of(2024, 1, 1),
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2024, 1, 1),
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");
    }
}
