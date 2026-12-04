package api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import api.dto.BatchPriceResponse;
import api.dto.BondRequest;
import api.dto.PriceRequest;
import api.service.BondApiService;
import com.jayway.jsonpath.JsonPath;
import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import core.instrument.StubConvention;
import core.pricing.BondPricer;
import core.solver.PriceBasis;
import core.solver.YieldSolver;
import core.solver.YieldSolverConfig;
import core.solver.YieldSolverException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** Batch stress, boundary and adversarial-input tests exercised through the live application context. */
@SpringBootTest
@AutoConfigureMockMvc
class StressAndAdversarialTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private BondApiService service;

    private static final int[] FREQUENCIES = {1, 2, 4, 12};
    private static final String[] DAY_COUNTS = {"30/360US", "30E/360", "ACT/360", "ACT/365F", "ACT/ACT-ISDA"};
    private static final LocalDate ISSUE = LocalDate.of(2024, 1, 1);
    private static final LocalDate SETTLEMENT = LocalDate.of(2024, 1, 1);
    private static final LocalDate MATURITY = LocalDate.of(2026, 1, 1);
    private static final BigDecimal FACE = new BigDecimal("100");
    private static final BigDecimal COUPON = new BigDecimal("0.05");
    private static final BigDecimal PRICE_YIELD = new BigDecimal("0.05");

    private static final String BOND = "{\"bondType\":\"FIXED_RATE\",\"faceValue\":100,\"couponRate\":0.05,"
            + "\"couponFrequency\":1,\"issueDate\":\"2024-01-01\",\"settlementDate\":\"2024-01-01\","
            + "\"maturityDate\":\"2026-01-01\",\"dayCountConvention\":\"ACT/ACT-ISDA\","
            + "\"businessDayConvention\":\"UNADJUSTED\",\"calendar\":\"WEEKEND_ONLY\"}";

    private static final String CURVE = "[{\"tenorYears\":0.25,\"zeroRate\":0.03},"
            + "{\"tenorYears\":1,\"zeroRate\":0.035},{\"tenorYears\":2,\"zeroRate\":0.04},"
            + "{\"tenorYears\":5,\"zeroRate\":0.05}]";

    // ----------------------------------------------------------------------------------------- STEP 1a

    @Test
    @DisplayName("Batch stress: N valid mixed bonds price with preserved order, zero errors and repeatable results")
    void batchStressPreservesOrderAndIsDeterministic() {
        int n = Integer.getInteger("stress.size", 10000);
        List<PriceRequest> requests = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            requests.add(batchItem(i));
        }

        long startNanos = System.nanoTime();
        BatchPriceResponse first = service.priceBatch(requests);
        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
        BatchPriceResponse second = service.priceBatch(requests);

        assertEquals(n, first.items().size(), "batch result size must equal N");
        assertEquals("SUCCESS", first.status(), "batch must report overall SUCCESS with zero errors");

        for (int i = 0; i < n; i++) {
            final int index = i;
            BatchPriceResponse.Item item = first.items().get(index);
            assertEquals(index, item.index(), "items must stay in input order by index");
            assertEquals("SUCCESS", item.status(),
                    () -> "item " + index + " must succeed but failed: " + first.items().get(index).error());

            BatchPriceResponse.Item repeat = second.items().get(index);
            assertEquals(0, item.dirtyPrice().compareTo(repeat.dirtyPrice()),
                    () -> "dirtyPrice differed between runs at index " + index);
            assertEquals(0, item.cleanPrice().compareTo(repeat.cleanPrice()),
                    () -> "cleanPrice differed between runs at index " + index);
            assertEquals(0, item.accruedInterest().compareTo(repeat.accruedInterest()),
                    () -> "accruedInterest differed between runs at index " + index);
        }

        long safeMs = Math.max(elapsedMs, 1L);
        double bondsPerSecond = n / (safeMs / 1000.0);
        System.out.println(String.format(Locale.ROOT,
                "STRESS_RESULT N=%d elapsedMs=%d bondsPerSec=%.1f", n, elapsedMs, bondsPerSecond));
    }

    private static PriceRequest batchItem(int i) {
        String dayCount = DAY_COUNTS[i % DAY_COUNTS.length];
        int selector = i % 3;
        if (selector == 1) {
            BondRequest bond = new BondRequest("ZERO_COUPON", FACE, BigDecimal.ZERO,
                    FREQUENCIES[i % FREQUENCIES.length], ISSUE, SETTLEMENT, MATURITY,
                    dayCount, "UNADJUSTED", "WEEKEND_ONLY", false, null, null);
            return new PriceRequest(bond, PRICE_YIELD);
        }
        if (selector == 2) {
            List<BondRequest.RepaymentRequest> repayments = List.of(
                    new BondRequest.RepaymentRequest(LocalDate.of(2025, 1, 1), new BigDecimal("40")),
                    new BondRequest.RepaymentRequest(LocalDate.of(2026, 1, 1), new BigDecimal("60")));
            BondRequest bond = new BondRequest("AMORTIZING", FACE, COUPON,
                    1, ISSUE, SETTLEMENT, MATURITY,
                    dayCount, "UNADJUSTED", "WEEKEND_ONLY", false, null, repayments);
            return new PriceRequest(bond, PRICE_YIELD);
        }
        BondRequest bond = new BondRequest("FIXED_RATE", FACE, COUPON,
                FREQUENCIES[i % FREQUENCIES.length], ISSUE, SETTLEMENT, MATURITY,
                dayCount, "UNADJUSTED", "WEEKEND_ONLY", false, null, null);
        return new PriceRequest(bond, PRICE_YIELD);
    }

    // ----------------------------------------------------------------------------------------- STEP 1b

    @Test
    @DisplayName("Boundary: maturity one day after settlement prices positively")
    void maturityOneDayAfterSettlement() {
        FixedRateBond bond = new FixedRateBond(FACE, COUPON, 1,
                LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 2), LocalDate.of(2024, 1, 1),
                "ACT/365F", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY");
        assertTrue(BondPricer.price(bond, COUPON).dirtyPrice().signum() > 0);
    }

    @Test
    @DisplayName("Boundary: maturity one hundred years out prices positively")
    void maturityOneHundredYearsOut() {
        FixedRateBond bond = new FixedRateBond(FACE, COUPON, 1,
                LocalDate.of(2024, 1, 1), LocalDate.of(2124, 1, 1), LocalDate.of(2024, 1, 1),
                "ACT/365F", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY");
        assertTrue(BondPricer.price(bond, COUPON).dirtyPrice().signum() > 0);
    }

    @Test
    @DisplayName("Boundary: settlement on 29 February prices positively")
    void settlementOnLeapDay() {
        FixedRateBond bond = new FixedRateBond(FACE, COUPON, 1,
                LocalDate.of(2024, 2, 29), LocalDate.of(2027, 2, 28), LocalDate.of(2024, 2, 29),
                "ACT/365F", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY");
        assertTrue(BondPricer.price(bond, COUPON).dirtyPrice().signum() > 0);
    }

    @Test
    @DisplayName("Boundary: month-end anchor with endOfMonth true prices positively")
    void monthEndAnchorWithEndOfMonthTrue() {
        FixedRateBond bond = new FixedRateBond(FACE, COUPON, CouponFrequency.SEMIANNUAL,
                LocalDate.of(2024, 1, 31), LocalDate.of(2026, 1, 31), LocalDate.of(2024, 1, 31),
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY", true, StubConvention.SHORT_FIRST);
        assertTrue(BondPricer.price(bond, COUPON).dirtyPrice().signum() > 0);
    }

    @Test
    @DisplayName("Boundary: a minus one percent yield solves and round-trips")
    void negativeOnePercentYieldRoundTrips() {
        FixedRateBond bond = annualBond();
        BigDecimal yield = new BigDecimal("-0.01");
        BigDecimal dirty = BondPricer.price(bond, yield).dirtyPrice();
        BigDecimal solved = YieldSolver.solve(bond, dirty, PriceBasis.DIRTY, YieldSolverConfig.defaults(1)).yield();
        assertTrue(yield.subtract(solved).abs().compareTo(new BigDecimal("1e-8")) <= 0,
                () -> "Expected yield " + yield + " but got " + solved);
    }

    @Test
    @DisplayName("Boundary: a two hundred percent yield solves")
    void twoHundredPercentYieldSolves() {
        FixedRateBond bond = annualBond();
        BigDecimal yield = new BigDecimal("2.00");
        BigDecimal dirty = BondPricer.price(bond, yield).dirtyPrice();
        BigDecimal solved = YieldSolver.solve(bond, dirty, PriceBasis.DIRTY, YieldSolverConfig.defaults(1)).yield();
        assertTrue(yield.subtract(solved).abs().compareTo(new BigDecimal("1e-8")) <= 0,
                () -> "Expected yield " + yield + " but got " + solved);
    }

    @Test
    @DisplayName("Boundary: an unreachable price reports the solver error within five seconds")
    void unreachablePriceReportsSolverErrorWithinTimeout() {
        FixedRateBond bond = annualBond();
        BigDecimal unreachable = BondPricer.price(bond, new BigDecimal("11")).dirtyPrice();
        assertTimeout(Duration.ofSeconds(5), () -> assertThrows(YieldSolverException.class,
                () -> YieldSolver.solve(bond, unreachable, PriceBasis.DIRTY, YieldSolverConfig.defaults(1))));
    }

    private static FixedRateBond annualBond() {
        return new FixedRateBond(FACE, COUPON, 1,
                LocalDate.of(2024, 1, 1), LocalDate.of(2026, 1, 1), LocalDate.of(2024, 1, 1),
                "ACT/ACT-ISDA", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY");
    }

    // ----------------------------------------------------------------------------------------- STEP 1c

    @Test
    @DisplayName("Adversarial: malformed requests return 400/422 with the error schema, never 500 or leaked internals")
    void malformedRequestsAreRejectedCleanly() throws Exception {
        // /price
        assertRejected("/price", "{\"bond\":" + BOND + "}");
        assertRejected("/price", "{\"bond\":null,\"yield\":0.05}");
        assertRejected("/price", "{\"bond\":" + BOND + ",\"yield\":\"abc\"}");
        assertRejected("/price", "{\"bond\":" + faceValue("-100") + ",\"yield\":0.05}");
        assertRejected("/price", "{\"bond\":" + faceValue("0") + ",\"yield\":0.05}");
        assertRejected("/price", "{\"bond\":" + field("businessDayConvention", "FOO") + ",\"yield\":0.05}");
        assertRejected("/price", "{\"bond\":" + BOND + ",\"yield\":-100}");
        assertRejected("/price", "{\"bond\":" + couponFrequency(7) + ",\"yield\":0.05}");

        // /yield
        assertRejected("/yield", "{\"bond\":" + BOND + ",\"basis\":\"DIRTY\"}");
        assertRejected("/yield", "{\"bond\":" + BOND + ",\"price\":100}");
        assertRejected("/yield", "{\"bond\":" + BOND + ",\"price\":100,\"basis\":\"FOO\"}");
        assertRejected("/yield", "{\"bond\":" + BOND + ",\"price\":\"abc\",\"basis\":\"DIRTY\"}");
        assertRejected("/yield", "{\"bond\":null,\"price\":100,\"basis\":\"DIRTY\"}");

        // /risk
        assertRejected("/risk", "{\"bond\":" + BOND + "}");
        assertRejected("/risk", "{\"bond\":null,\"yield\":0.05}");
        assertRejected("/risk", "{\"bond\":" + BOND + ",\"yield\":\"abc\"}");
        assertRejected("/risk", "{\"bond\":" + BOND + ",\"yield\":-100}");

        // /elasticity
        assertRejected("/elasticity", "{\"prices\":[10],\"quantities\":[40]}");
        assertRejected("/elasticity", "{\"prices\":[10,20],\"quantities\":[40]}");
        assertRejected("/elasticity", "{\"prices\":[10,10],\"quantities\":[40,20]}");
        assertRejected("/elasticity", "{}");
        assertRejected("/elasticity", "{\"prices\":[0,20],\"quantities\":[40,20]}");

        // /price/batch
        assertRejected("/price/batch", "{}");
        assertRejected("/price/batch", "{\"items\":123}");
        assertRejected("/price/batch", "{\"items\":\"x\"}");

        // /curve/price
        assertRejected("/curve/price", "{\"bond\":null,\"curve\":" + CURVE + ",\"spread\":0}");
        assertRejected("/curve/price", "{\"bond\":" + BOND + ",\"spread\":0}");
        assertRejected("/curve/price", "{\"bond\":" + BOND + ",\"curve\":[],\"spread\":0}");
        assertRejected("/curve/price", "{\"bond\":" + BOND + ",\"curve\":[{\"tenorYears\":1,\"zeroRate\":0.03}],\"spread\":0}");
        assertRejected("/curve/price", "{\"bond\":" + BOND + ",\"curve\":" + CURVE + ",\"spread\":\"abc\"}");
        assertRejected("/curve/price", "{\"bond\":" + BOND + ",\"curve\":" + CURVE + ",\"spread\":-5}");

        // /spread/z
        assertRejected("/spread/z", "{\"bond\":" + BOND + ",\"curve\":" + CURVE + ",\"basis\":\"DIRTY\"}");
        assertRejected("/spread/z", "{\"bond\":" + BOND + ",\"curve\":" + CURVE + ",\"price\":100}");
        assertRejected("/spread/z", "{\"bond\":" + BOND + ",\"curve\":" + CURVE + ",\"price\":100,\"basis\":\"FOO\"}");
        assertRejected("/spread/z", "{\"bond\":null,\"curve\":" + CURVE + ",\"price\":100,\"basis\":\"DIRTY\"}");
        assertRejected("/spread/z", "{\"bond\":" + BOND + ",\"curve\":" + CURVE + ",\"price\":1000000000,\"basis\":\"DIRTY\"}");
    }

    private void assertRejected(String url, String body) throws Exception {
        MockHttpServletResponse response = mockMvc.perform(post(url)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
        int status = response.getStatus();
        String content = response.getContentAsString();

        assertNotEquals(500, status, () -> url + " returned 500 for body " + body + " -> " + content);
        assertTrue(status == 400 || status == 422,
                () -> url + " expected 400 or 422 but was " + status + " for body " + body + " -> " + content);
        assertFalse(content.contains("Exception"), () -> url + " response leaked 'Exception': " + content);
        assertFalse(content.contains("at com."), () -> url + " response leaked a stack frame: " + content);
        assertEquals("ERROR", JsonPath.read(content, "$.status"),
                () -> url + " response is not the error schema: " + content);
        Object code = JsonPath.read(content, "$.code");
        assertTrue(code instanceof String && !((String) code).isBlank(),
                () -> url + " response has no error code: " + content);
    }

    private static String faceValue(String value) {
        return BOND.replace("\"faceValue\":100", "\"faceValue\":" + value);
    }

    private static String couponFrequency(int value) {
        return BOND.replace("\"couponFrequency\":1", "\"couponFrequency\":" + value);
    }

    private static String field(String name, String value) {
        return BOND.replace("\"" + name + "\":\"UNADJUSTED\"", "\"" + name + "\":\"" + value + "\"");
    }
}
