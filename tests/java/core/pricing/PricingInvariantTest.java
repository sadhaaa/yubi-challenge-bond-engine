package core.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import core.calculation.CalculationPathAgreement;
import core.calculation.BigDecimalCalculationPath;
import core.calculation.DoubleCalculationPath;
import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import core.solver.PriceBasis;
import core.solver.YieldSolver;
import core.solver.YieldSolverConfig;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Checks core pricing invariants across price, yield, repeatability, concurrency, and numeric paths. */
class PricingInvariantTest {
    private static final BigDecimal PAR_YIELD = new BigDecimal("0.05");
    private static final BigDecimal PRICE_YIELD = new BigDecimal("0.07");

    /** At issue-date settlement, aligned annual coupons, 30/360, and annual compounding, coupon equals yield gives par. */
    @Test
    @DisplayName("Coupon equals yield at issue-date settlement under matching annual conventions gives par")
    void pricesAtParWhenCouponEqualsYieldUnderConsistentConditions() {
        FixedRateBond bond = parBond();

        BigDecimal dirtyPrice = BondPricer.price(bond, PAR_YIELD).dirtyPrice();

        assertEquals(0, dirtyPrice.compareTo(bond.faceValue()));
    }

    /** Increasing the annual yield while holding all bond terms constant lowers its dirty price. */
    @Test
    @DisplayName("A higher yield lowers the same bond's dirty price")
    void increasingYieldDecreasesDirtyPrice() {
        FixedRateBond bond = parBond();
        BigDecimal lowerYield = new BigDecimal("0.04");
        BigDecimal higherYield = new BigDecimal("0.06");

        BigDecimal priceAtLowerYield = BondPricer.price(bond, lowerYield).dirtyPrice();
        BigDecimal priceAtHigherYield = BondPricer.price(bond, higherYield).dirtyPrice();

        assertTrue(priceAtHigherYield.compareTo(priceAtLowerYield) < 0);
    }

    /** Prices a bond, solves its dirty price to yield, and reprices within the solver's configured tolerance. */
    @Test
    @DisplayName("Dirty price to yield to price round trip stays within solver tolerance")
    void dirtyPriceYieldPriceRoundTripStaysWithinSolverTolerance() {
        FixedRateBond bond = parBond();
        BigDecimal originalPrice = BondPricer.price(bond, PRICE_YIELD).dirtyPrice();
        YieldSolverConfig config = YieldSolverConfig.defaults(bond.frequency().periodsPerYear());
        BigDecimal recoveredYield = YieldSolver.solve(bond, originalPrice, PriceBasis.DIRTY, config).yield();
        BigDecimal repriced = BondPricer.price(bond, recoveredYield).dirtyPrice();

        assertTrue(originalPrice.subtract(repriced).abs().compareTo(config.tolerance()) <= 0);
    }

    /** Repeated identical inputs produce exactly equal immutable pricing results. */
    @Test
    @DisplayName("Repeated pricing calls are deterministic")
    void repeatedPricingCallsAreDeterministic() {
        FixedRateBond bond = parBond();
        BigDecimal expected = BondPricer.price(bond, PRICE_YIELD).dirtyPrice();

        for (int attempt = 0; attempt < 10; attempt++) {
            assertEquals(expected, BondPricer.price(bond, PRICE_YIELD).dirtyPrice());
        }
    }

    /** Runs simultaneous price calls with executor sizes 1, 4, and 16 and compares with the serial result. */
    @Test
    @DisplayName("Pricing remains thread safe with 1, 4, and 16 worker threads")
    void pricingIsThreadSafeAcrossOneFourAndSixteenThreads() throws Exception {
        FixedRateBond bond = parBond();
        BigDecimal expected = BondPricer.price(bond, PRICE_YIELD).dirtyPrice();

        assertConcurrentPricesMatch(bond, expected, 1);
        assertConcurrentPricesMatch(bond, expected, 4);
        assertConcurrentPricesMatch(bond, expected, 16);
    }

    /** Confirms this test uses the calculation-path agreement tolerance already documented by production code. */
    @Test
    @DisplayName("BigDecimal and double pricing paths agree within the documented tolerance")
    void bigDecimalAndDoublePathsAgreeWithinDocumentedTolerance() {
        FixedRateBond bond = parBond();
        double referencePrice = new BigDecimalCalculationPath().dirtyPrice(bond, PRICE_YIELD.doubleValue());
        double doublePrice = new DoubleCalculationPath().dirtyPrice(bond, PRICE_YIELD.doubleValue());

        assertTrue(Math.abs(referencePrice - doublePrice) <= CalculationPathAgreement.ABSOLUTE_TOLERANCE);
    }

    private static void assertConcurrentPricesMatch(FixedRateBond bond, BigDecimal expected, int threadCount)
            throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<BigDecimal>> futures = new ArrayList<>();

        try (executor) {
            for (int task = 0; task < threadCount; task++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return BondPricer.price(bond, PRICE_YIELD).dirtyPrice();
                }));
            }

            try {
                assertTrue(ready.await(30, TimeUnit.SECONDS));
            } finally {
                start.countDown();
            }

            for (Future<BigDecimal> future : futures) {
                assertEquals(expected, future.get());
            }
        }
    }

    private static FixedRateBond parBond() {
        LocalDate issueDate = LocalDate.of(2026, 1, 1);
        return new FixedRateBond(
                new BigDecimal("100"),
                PAR_YIELD,
                CouponFrequency.ANNUAL,
                issueDate,
                LocalDate.of(2028, 1, 1),
                issueDate,
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");
    }
}
