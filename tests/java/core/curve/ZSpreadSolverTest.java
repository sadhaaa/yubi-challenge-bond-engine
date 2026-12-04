package core.curve;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests z-spread round-trip recovery, unreachable targets and negative spreads. */
class ZSpreadSolverTest {

    private static final BigDecimal SPREAD_TOLERANCE = new BigDecimal("1e-10");

    @Test
    @DisplayName("Round trip: solving the price produced by a spread recovers that spread")
    void roundTripRecoversSpread() {
        FixedRateBond bond = bond();
        ZeroCurve curve = curve();
        BigDecimal spread = new BigDecimal("0.0075");

        BigDecimal target = CurvePricer.dirtyPrice(bond, curve, spread);
        BigDecimal solved = ZSpreadSolver.solve(bond, curve, target).zSpread();

        assertTrue(spread.subtract(solved).abs().compareTo(SPREAD_TOLERANCE) <= 0,
                () -> "Expected spread " + spread + " but got " + solved);
    }

    @Test
    @DisplayName("A negative spread is recovered on round trip")
    void negativeSpreadWorks() {
        FixedRateBond bond = bond();
        ZeroCurve curve = curve();
        BigDecimal spread = new BigDecimal("-0.0025");

        BigDecimal target = CurvePricer.dirtyPrice(bond, curve, spread);
        BigDecimal solved = ZSpreadSolver.solve(bond, curve, target).zSpread();

        assertTrue(solved.signum() < 0, () -> "Expected a negative spread but got " + solved);
        assertTrue(spread.subtract(solved).abs().compareTo(SPREAD_TOLERANCE) <= 0,
                () -> "Expected spread " + spread + " but got " + solved);
    }

    @Test
    @DisplayName("An unreachable target price throws a z-spread solver exception")
    void unreachableTargetThrows() {
        FixedRateBond bond = bond();
        ZeroCurve curve = curve();

        assertThrows(ZSpreadSolverException.class,
                () -> ZSpreadSolver.solve(bond, curve, new BigDecimal("1000000000")));
    }

    private static ZeroCurve curve() {
        return new ZeroCurve(List.of(
                new ZeroCurve.Point(new BigDecimal("0.25"), new BigDecimal("0.030")),
                new ZeroCurve.Point(new BigDecimal("1.0"), new BigDecimal("0.035")),
                new ZeroCurve.Point(new BigDecimal("2.0"), new BigDecimal("0.040")),
                new ZeroCurve.Point(new BigDecimal("3.0"), new BigDecimal("0.045")),
                new ZeroCurve.Point(new BigDecimal("5.0"), new BigDecimal("0.050"))));
    }

    private static FixedRateBond bond() {
        return new FixedRateBond(
                new BigDecimal("100"),
                new BigDecimal("0.05"),
                CouponFrequency.ANNUAL,
                LocalDate.of(2024, 1, 1),
                LocalDate.of(2027, 1, 1),
                LocalDate.of(2024, 1, 1),
                "ACT/ACT-ISDA",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");
    }
}
