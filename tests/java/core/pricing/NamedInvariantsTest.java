package core.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import api.dto.BatchPriceResponse;
import api.dto.BondRequest;
import api.dto.PriceRequest;
import api.service.BondApiService;
import api.service.BondRequestMapper;
import core.cashflow.CashFlow;
import core.cashflow.CashFlowGenerator;
import core.instrument.AmortizingBond;
import core.instrument.Bond;
import core.instrument.ZeroCouponBond;
import core.risk.BondRiskMeasures;
import core.risk.BondRiskResult;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/**
 * Named, hand-built bond invariants (INV-01..INV-07) exercised against the production
 * pricing, accrued-interest, risk, cash-flow and batch code paths.
 */
class NamedInvariantsTest {
    private final BondRequestMapper mapper = new BondRequestMapper();
    private final ThreadPoolExecutor batchExecutor = new ThreadPoolExecutor(
            4, 4, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(128),
            new ThreadPoolExecutor.CallerRunsPolicy());
    private final BondApiService service = new BondApiService(mapper, batchExecutor);

    private static final MathContext MC = MathContext.DECIMAL128;
    private static final BigDecimal FACE = new BigDecimal("100");
    private static final BigDecimal YIELD = new BigDecimal("0.05");
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal TOL_1E20 = new BigDecimal("1E-20");
    private static final BigDecimal TOL_1E12 = new BigDecimal("1E-12");
    private static final BigDecimal REL_1E5 = new BigDecimal("1E-5");
    private static final BigDecimal REL_1E4 = new BigDecimal("1E-4");

    private static final LocalDate D2024 = LocalDate.of(2024, 1, 1);

    /** Eight hand-built valid bonds: fixed-rate, zero-coupon, amortizing; frequencies 1/2/4/12;
     *  four day counts; settlement on coupon date (issue) and between coupon dates. */
    private static List<PriceRequest> requests() {
        List<PriceRequest> list = new ArrayList<>();
        // 1. Fixed-rate, freq 1, 30/360US, settlement ON coupon date (= issue).
        list.add(req(new BondRequest("FIXED_RATE", FACE, new BigDecimal("0.05"), 1,
                D2024, D2024, LocalDate.of(2027, 1, 1),
                "30/360US", "UNADJUSTED", "WEEKEND_ONLY", false, null, null)));
        // 2. Fixed-rate, freq 2, ACT/365F, settlement BETWEEN coupon dates.
        list.add(req(new BondRequest("FIXED_RATE", FACE, new BigDecimal("0.06"), 2,
                D2024, LocalDate.of(2024, 4, 15), LocalDate.of(2027, 1, 1),
                "ACT/365F", "UNADJUSTED", "WEEKEND_ONLY", false, null, null)));
        // 3. Fixed-rate, freq 4, ACT/ACT-ISDA, settlement BETWEEN coupon dates.
        list.add(req(new BondRequest("FIXED_RATE", FACE, new BigDecimal("0.04"), 4,
                D2024, LocalDate.of(2024, 2, 20), LocalDate.of(2026, 1, 1),
                "ACT/ACT-ISDA", "UNADJUSTED", "WEEKEND_ONLY", false, null, null)));
        // 4. Fixed-rate, freq 12, 30E/360, settlement ON coupon date (= issue).
        list.add(req(new BondRequest("FIXED_RATE", FACE, new BigDecimal("0.045"), 12,
                D2024, D2024, LocalDate.of(2026, 1, 1),
                "30E/360", "UNADJUSTED", "WEEKEND_ONLY", false, null, null)));
        // 5. Zero-coupon, freq 1, 30/360US, settlement 2 years before maturity.
        list.add(req(zeroCouponTwoYear()));
        // 6. Zero-coupon, freq 2, ACT/365F.
        list.add(req(new BondRequest("ZERO_COUPON", FACE, BigDecimal.ZERO, 2,
                D2024, D2024, LocalDate.of(2028, 1, 1),
                "ACT/365F", "UNADJUSTED", "WEEKEND_ONLY", false, null, null)));
        // 7. Amortizing, freq 1, 30E/360, repayments 33/33/34 summing to face.
        list.add(req(new BondRequest("AMORTIZING", FACE, new BigDecimal("0.05"), 1,
                D2024, D2024, LocalDate.of(2027, 1, 1),
                "30E/360", "UNADJUSTED", "WEEKEND_ONLY", false, null, List.of(
                        new BondRequest.RepaymentRequest(LocalDate.of(2025, 1, 1), new BigDecimal("33")),
                        new BondRequest.RepaymentRequest(LocalDate.of(2026, 1, 1), new BigDecimal("33")),
                        new BondRequest.RepaymentRequest(LocalDate.of(2027, 1, 1), new BigDecimal("34"))))));
        // 8. Amortizing, freq 1, ACT/365F, repayments 50/50 summing to face.
        list.add(req(new BondRequest("AMORTIZING", FACE, new BigDecimal("0.07"), 1,
                D2024, D2024, LocalDate.of(2026, 1, 1),
                "ACT/365F", "UNADJUSTED", "WEEKEND_ONLY", false, null, List.of(
                        new BondRequest.RepaymentRequest(LocalDate.of(2025, 1, 1), new BigDecimal("50")),
                        new BondRequest.RepaymentRequest(LocalDate.of(2026, 1, 1), new BigDecimal("50"))))));
        return list;
    }

    private static BondRequest zeroCouponTwoYear() {
        return new BondRequest("ZERO_COUPON", FACE, BigDecimal.ZERO, 1,
                D2024, D2024, LocalDate.of(2026, 1, 1),
                "30/360US", "UNADJUSTED", "WEEKEND_ONLY", false, null, null);
    }

    private static PriceRequest req(BondRequest bond) {
        return new PriceRequest(bond, YIELD);
    }

    private List<Bond> bonds() {
        return requests().stream().map(r -> mapper.toBond(r.bond())).toList();
    }

    private static BigDecimal dirty(Bond bond, BigDecimal yield) {
        return BondPricer.price(bond, yield).dirtyPrice();
    }

    // ----------------------------------------------------------------------------------------- INV-01

    @Test
    void INV_01_cleanEqualsDirtyMinusAccrued() {
        for (Bond bond : bonds()) {
            BigDecimal dirty = dirty(bond, YIELD);
            BigDecimal accrued = AccruedInterestCalculator.accruedInterest(bond);
            BigDecimal clean = PriceConversions.cleanPrice(bond, dirty);
            BigDecimal cleanDiff = clean.subtract(dirty.subtract(accrued)).abs();
            assertTrue(cleanDiff.compareTo(TOL_1E20) <= 0,
                    () -> describe(bond) + ": clean=" + clean + " dirty-accrued=" + dirty.subtract(accrued)
                            + " diff=" + cleanDiff);
            BigDecimal roundTrip = PriceConversions.dirtyPrice(bond, clean);
            BigDecimal roundTripDiff = roundTrip.subtract(dirty).abs();
            assertTrue(roundTripDiff.compareTo(TOL_1E20) <= 0,
                    () -> describe(bond) + ": dirty round trip=" + roundTrip + " original=" + dirty
                            + " diff=" + roundTripDiff);
        }
    }

    // ----------------------------------------------------------------------------------------- INV-02

    @Test
    void INV_02_accruedZeroOnCouponDate() {
        // Fixed-rate bond #1 settles exactly on a coupon date (= issue): accrued must be zero.
        Bond onCouponDate = bonds().get(0);
        BigDecimal accruedOnDate = AccruedInterestCalculator.accruedInterest(onCouponDate);
        assertTrue(accruedOnDate.compareTo(BigDecimal.ZERO) == 0,
                () -> describe(onCouponDate) + ": accrued on coupon date expected 0 but was " + accruedOnDate);

        // For every bond: 0 <= accrued < one full period coupon (face*rate/frequency).
        for (Bond bond : bonds()) {
            BigDecimal accrued = AccruedInterestCalculator.accruedInterest(bond);
            assertTrue(accrued.signum() >= 0,
                    () -> describe(bond) + ": accrued must be non-negative but was " + accrued);
            BigDecimal fullPeriodCoupon = bond.faceValue().multiply(bond.couponRate(), MC)
                    .divide(BigDecimal.valueOf(bond.frequency().periodsPerYear()), MC);
            if (bond.couponRate().signum() > 0) {
                assertTrue(accrued.compareTo(fullPeriodCoupon) < 0,
                        () -> describe(bond) + ": accrued=" + accrued + " must be < full period coupon "
                                + fullPeriodCoupon);
            } else {
                // Zero-coupon: the full period coupon is zero, so accrued is exactly zero.
                assertTrue(accrued.signum() == 0,
                        () -> describe(bond) + ": zero-coupon accrued expected 0 but was " + accrued);
            }
        }
    }

    // ----------------------------------------------------------------------------------------- INV-03

    @Test
    void INV_03_amortizingPrincipalSumsToFace() {
        boolean sawAmortizing = false;
        for (Bond bond : bonds()) {
            if (!(bond instanceof AmortizingBond)) continue;
            sawAmortizing = true;
            BigDecimal principalSum = BigDecimal.ZERO;
            for (CashFlow flow : CashFlowGenerator.generate(bond)) {
                principalSum = principalSum.add(flow.principalAmount());
            }
            BigDecimal sum = principalSum;
            assertTrue(sum.compareTo(bond.faceValue()) == 0,
                    () -> describe(bond) + ": principal paid sum=" + sum + " must equal faceValue "
                            + bond.faceValue());
        }
        assertTrue(sawAmortizing, "expected at least one amortizing bond in the fixed list");
    }

    // ----------------------------------------------------------------------------------------- INV-04

    @Test
    void INV_04_zeroCouponClosedForm() {
        Bond zero = mapper.toBond(zeroCouponTwoYear());
        BigDecimal dirty = dirty(zero, YIELD);
        // Hand formula: face / (1.05)^2, not via BondPricer.
        BigDecimal expected = FACE.divide(new BigDecimal("1.05").pow(2), MC);
        BigDecimal diff = dirty.subtract(expected).abs();
        assertTrue(diff.compareTo(TOL_1E12) <= 0,
                () -> describe(zero) + ": dirty=" + dirty + " expected face/1.05^2=" + expected
                        + " diff=" + diff);
    }

    // ----------------------------------------------------------------------------------------- INV-05

    @Test
    void INV_05_zeroCouponMacaulayEqualsMaturity() {
        Bond zero = mapper.toBond(zeroCouponTwoYear());
        BigDecimal macaulay = BondRiskMeasures.calculate(zero, YIELD).macaulayDuration();
        BigDecimal diff = macaulay.subtract(new BigDecimal("2.0")).abs();
        assertTrue(diff.compareTo(TOL_1E12) <= 0,
                () -> describe(zero) + ": Macaulay duration=" + macaulay + " expected 2.0 diff=" + diff);
    }

    // ----------------------------------------------------------------------------------------- INV-06

    @Test
    void INV_06_riskMatchesFiniteDifference() {
        BigDecimal h = new BigDecimal("0.00001");       // 1e-5
        BigDecimal bp = new BigDecimal("0.0001");        // 1 basis point
        BigDecimal twoH = h.multiply(TWO);
        BigDecimal hSquared = h.multiply(h);

        for (Bond bond : bonds()) {
            BondRiskResult analytic = BondRiskMeasures.calculate(bond, YIELD);

            BigDecimal price = dirty(bond, YIELD);
            BigDecimal priceUp = dirty(bond, YIELD.add(h));
            BigDecimal priceDown = dirty(bond, YIELD.subtract(h));

            BigDecimal modifiedFd = priceDown.subtract(priceUp).divide(twoH.multiply(price, MC), MC);
            BigDecimal convexityFd = priceUp.add(priceDown).subtract(price.multiply(TWO))
                    .divide(hSquared.multiply(price, MC), MC);

            BigDecimal priceUpBp = dirty(bond, YIELD.add(bp));
            BigDecimal priceDownBp = dirty(bond, YIELD.subtract(bp));
            BigDecimal dv01Fd = priceUpBp.subtract(priceDownBp).abs().divide(TWO, MC);

            assertRelativeClose(bond, "modifiedDuration", analytic.modifiedDuration(), modifiedFd, REL_1E5);
            assertRelativeClose(bond, "convexity", analytic.convexity(), convexityFd, REL_1E5);
            assertRelativeClose(bond, "dv01", analytic.dv01(), dv01Fd, REL_1E4);
        }
    }

    private static void assertRelativeClose(Bond bond, String metric, BigDecimal analytic,
            BigDecimal finiteDifference, BigDecimal relativeTolerance) {
        BigDecimal relative = analytic.subtract(finiteDifference).abs()
                .divide(analytic.abs(), MC);
        assertTrue(relative.compareTo(relativeTolerance) <= 0,
                () -> describe(bond) + ": " + metric + " analytic=" + analytic
                        + " finiteDifference=" + finiteDifference + " relative=" + relative
                        + " tolerance=" + relativeTolerance);
    }

    // ----------------------------------------------------------------------------------------- INV-07

    @Test
    void INV_07_batchOrderInvariance() {
        List<PriceRequest> forwardRequests = requests();
        List<PriceRequest> reversedRequests = new ArrayList<>(forwardRequests);
        Collections.reverse(reversedRequests);

        BatchPriceResponse forward = service.priceBatch(forwardRequests);
        BatchPriceResponse reversed = service.priceBatch(reversedRequests);

        int n = forwardRequests.size();
        assertEquals(n, forward.items().size());
        assertEquals(n, reversed.items().size());

        for (int i = 0; i < n; i++) {
            BatchPriceResponse.Item forwardItem = forward.items().get(i);
            BatchPriceResponse.Item reversedItem = reversed.items().get(n - 1 - i);
            final int index = i;
            assertEquals("SUCCESS", forwardItem.status(),
                    () -> "forward item " + index + " failed: " + forward.items().get(index).error());
            assertEquals("SUCCESS", reversedItem.status(),
                    () -> "reversed item for bond " + index + " failed: " + reversedItem.error());
            assertTrue(forwardItem.dirtyPrice().compareTo(reversedItem.dirtyPrice()) == 0,
                    () -> "bond " + index + ": dirtyPrice differs forward=" + forwardItem.dirtyPrice()
                            + " reversed=" + reversedItem.dirtyPrice());
            assertTrue(forwardItem.cleanPrice().compareTo(reversedItem.cleanPrice()) == 0,
                    () -> "bond " + index + ": cleanPrice differs forward=" + forwardItem.cleanPrice()
                            + " reversed=" + reversedItem.cleanPrice());
            assertTrue(forwardItem.accruedInterest().compareTo(reversedItem.accruedInterest()) == 0,
                    () -> "bond " + index + ": accruedInterest differs forward=" + forwardItem.accruedInterest()
                            + " reversed=" + reversedItem.accruedInterest());
        }
    }

    private static String describe(Bond bond) {
        return bond.getClass().getSimpleName() + "[freq=" + bond.frequency().periodsPerYear()
                + ", dc=" + bond.dayCountConvention() + ", settle=" + bond.settlementDate()
                + ", maturity=" + bond.maturityDate() + "]";
    }
}
