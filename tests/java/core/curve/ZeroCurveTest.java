package core.curve;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests every ZeroCurve validation rule and its interpolation/extrapolation behaviour. */
class ZeroCurveTest {

    private static final BigDecimal TOLERANCE = new BigDecimal("1e-15");

    @Test
    @DisplayName("Rejects fewer than two points")
    void rejectsFewerThanTwoPoints() {
        assertThrows(IllegalArgumentException.class,
                () -> new ZeroCurve(List.of(new ZeroCurve.Point(new BigDecimal("1"), new BigDecimal("0.03")))));
    }

    @Test
    @DisplayName("Rejects a non-positive tenor")
    void rejectsNonPositiveTenor() {
        assertThrows(IllegalArgumentException.class,
                () -> new ZeroCurve(List.of(
                        new ZeroCurve.Point(BigDecimal.ZERO, new BigDecimal("0.03")),
                        new ZeroCurve.Point(new BigDecimal("2"), new BigDecimal("0.04")))));
        assertThrows(IllegalArgumentException.class,
                () -> new ZeroCurve(List.of(
                        new ZeroCurve.Point(new BigDecimal("-1"), new BigDecimal("0.03")),
                        new ZeroCurve.Point(new BigDecimal("2"), new BigDecimal("0.04")))));
    }

    @Test
    @DisplayName("Rejects tenors that are not strictly increasing")
    void rejectsNonIncreasingTenors() {
        assertThrows(IllegalArgumentException.class,
                () -> new ZeroCurve(List.of(
                        new ZeroCurve.Point(new BigDecimal("2"), new BigDecimal("0.03")),
                        new ZeroCurve.Point(new BigDecimal("2"), new BigDecimal("0.04")))));
        assertThrows(IllegalArgumentException.class,
                () -> new ZeroCurve(List.of(
                        new ZeroCurve.Point(new BigDecimal("3"), new BigDecimal("0.03")),
                        new ZeroCurve.Point(new BigDecimal("1"), new BigDecimal("0.04")))));
    }

    @Test
    @DisplayName("Rejects a null rate or null tenor")
    void rejectsNullRateOrTenor() {
        assertThrows(IllegalArgumentException.class,
                () -> new ZeroCurve.Point(new BigDecimal("1"), null));
        assertThrows(IllegalArgumentException.class,
                () -> new ZeroCurve.Point(null, new BigDecimal("0.03")));
    }

    @Test
    @DisplayName("Interpolates linearly between knots without the extrapolation flag")
    void interpolatesLinearlyInsideRange() {
        ZeroCurve curve = new ZeroCurve(List.of(
                new ZeroCurve.Point(new BigDecimal("1"), new BigDecimal("0.02")),
                new ZeroCurve.Point(new BigDecimal("3"), new BigDecimal("0.04"))));

        ZeroCurve.Rate mid = curve.zeroRate(new BigDecimal("2"));
        assertFalse(mid.extrapolated());
        assertTrue(mid.rate().subtract(new BigDecimal("0.03")).abs().compareTo(TOLERANCE) <= 0,
                () -> "Expected 0.03 but got " + mid.rate());

        ZeroCurve.Rate onKnot = curve.zeroRate(new BigDecimal("1"));
        assertFalse(onKnot.extrapolated());
        assertEquals(0, onKnot.rate().compareTo(new BigDecimal("0.02")));
    }

    @Test
    @DisplayName("Flat-extrapolates and flags points outside the curve range")
    void flatExtrapolatesOutsideRange() {
        ZeroCurve curve = new ZeroCurve(List.of(
                new ZeroCurve.Point(new BigDecimal("1"), new BigDecimal("0.02")),
                new ZeroCurve.Point(new BigDecimal("3"), new BigDecimal("0.04"))));

        ZeroCurve.Rate below = curve.zeroRate(new BigDecimal("0.5"));
        assertTrue(below.extrapolated());
        assertEquals(0, below.rate().compareTo(new BigDecimal("0.02")));

        ZeroCurve.Rate above = curve.zeroRate(new BigDecimal("5"));
        assertTrue(above.extrapolated());
        assertEquals(0, above.rate().compareTo(new BigDecimal("0.04")));
    }
}
