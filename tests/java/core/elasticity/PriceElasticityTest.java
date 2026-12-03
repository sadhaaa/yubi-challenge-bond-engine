package core.elasticity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests the assumed log-log demand model and its input validation rules. */
class PriceElasticityTest {

    @Test
    @DisplayName("Fits a known exact power-law demand relationship")
    void fitsExactPowerLaw() {
        PriceElasticityResult result = PriceElasticity.fit(
                new double[]{1, 2, 4, 8},
                new double[]{100, 25, 6.25, 1.5625});

        assertEquals(-2, result.beta(), 1e-12);
        assertEquals(Math.log(100), result.alpha(), 1e-12);
        assertEquals(1, result.rSquared(), 1e-12);
    }

    @Test
    @DisplayName("Rejects a non-positive price")
    void rejectsNonPositivePrice() {
        assertThrows(IllegalArgumentException.class,
                () -> PriceElasticity.fit(new double[]{0, 2}, new double[]{1, 2}));
    }

    @Test
    @DisplayName("Rejects a non-positive quantity")
    void rejectsNonPositiveQuantity() {
        assertThrows(IllegalArgumentException.class,
                () -> PriceElasticity.fit(new double[]{1, 2}, new double[]{1, 0}));
    }

    @Test
    @DisplayName("Rejects a NaN observation")
    void rejectsNaNObservation() {
        assertThrows(IllegalArgumentException.class,
                () -> PriceElasticity.fit(new double[]{1, Double.NaN}, new double[]{1, 2}));
    }

    @Test
    @DisplayName("Rejects a null observation array")
    void rejectsNullArray() {
        assertThrows(IllegalArgumentException.class,
                () -> PriceElasticity.fit(null, new double[]{1, 2}));
    }

    @Test
    @DisplayName("Rejects observation arrays with different lengths")
    void rejectsMismatchedArrayLengths() {
        assertThrows(IllegalArgumentException.class,
                () -> PriceElasticity.fit(new double[]{1, 2}, new double[]{1}));
    }

    @Test
    @DisplayName("Rejects fewer than two observations")
    void rejectsFewerThanTwoObservations() {
        assertThrows(IllegalArgumentException.class,
                () -> PriceElasticity.fit(new double[]{1}, new double[]{2}));
    }

    @Test
    @DisplayName("Rejects identical price observations")
    void rejectsIdenticalPrices() {
        assertThrows(IllegalArgumentException.class,
                () -> PriceElasticity.fit(new double[]{2, 2}, new double[]{1, 2}));
    }
}
