package api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import api.dto.BatchPriceResponse;
import api.dto.BondRequest;
import api.dto.PriceRequest;
import api.dto.PriceResponse;
import api.service.BondApiService;
import api.service.CalcMode;
import core.calculation.CalculationPathAgreement;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Tests for the {@code ?mode=fast} double calculation path on the price endpoints. */
@SpringBootTest
@AutoConfigureMockMvc
class FastModeTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private BondApiService service;

    private static final BigDecimal FACE = new BigDecimal("100");
    private static final BigDecimal YIELD = new BigDecimal("0.05");
    private static final LocalDate ISSUE = LocalDate.of(2024, 1, 1);
    private static final LocalDate SETTLEMENT = LocalDate.of(2024, 1, 1);
    private static final int[] FREQUENCIES = {1, 2, 4, 12};
    private static final String[] DAY_COUNTS = {"30/360US", "30E/360", "ACT/360", "ACT/365F", "ACT/ACT-ISDA"};
    private static final double[] COUPONS = {0.03, 0.04, 0.05, 0.06, 0.07};

    private static final String BOND = "{\"bondType\":\"FIXED_RATE\",\"faceValue\":100,\"couponRate\":0.05,"
            + "\"couponFrequency\":1,\"issueDate\":\"2024-01-01\",\"settlementDate\":\"2024-01-01\","
            + "\"maturityDate\":\"2026-01-01\",\"dayCountConvention\":\"ACT/ACT-ISDA\","
            + "\"businessDayConvention\":\"UNADJUSTED\",\"calendar\":\"WEEKEND_ONLY\"}";

    // ----------------------------------------------------------------------------------------- STEP 4a

    @Test
    void referenceAndFastAgreeOnDirtyCleanAndAccruedForManyBonds() {
        List<PriceRequest> bonds = parityBonds();
        assertTrue(bonds.size() >= 200, "expected at least 200 generated bonds but got " + bonds.size());

        BigDecimal tolerance = BigDecimal.valueOf(CalculationPathAgreement.ABSOLUTE_TOLERANCE);
        for (int i = 0; i < bonds.size(); i++) {
            PriceRequest request = bonds.get(i);
            PriceResponse reference = service.price(request, CalcMode.REFERENCE);
            PriceResponse fast = service.price(request, CalcMode.FAST);
            final int index = i;
            assertWithinTolerance("dirtyPrice", index, request, reference.dirtyPrice(), fast.dirtyPrice(), tolerance);
            assertWithinTolerance("cleanPrice", index, request, reference.cleanPrice(), fast.cleanPrice(), tolerance);
            assertWithinTolerance("accruedInterest", index, request, reference.accruedInterest(), fast.accruedInterest(), tolerance);
        }
    }

    private static void assertWithinTolerance(String field, int index, PriceRequest request,
            BigDecimal reference, BigDecimal fast, BigDecimal tolerance) {
        BigDecimal difference = reference.subtract(fast).abs();
        assertTrue(difference.compareTo(tolerance) <= 0,
                () -> "bond " + index + " " + request.bond().bondType() + " freq=" + request.bond().couponFrequency()
                        + " dc=" + request.bond().dayCountConvention() + ": " + field
                        + " reference=" + reference + " fast=" + fast + " diff=" + difference);
    }

    private static List<PriceRequest> parityBonds() {
        List<PriceRequest> bonds = new ArrayList<>();
        LocalDate maturity3y = ISSUE.plusYears(3);
        for (int frequency : FREQUENCIES) {
            for (String dayCount : DAY_COUNTS) {
                for (double coupon : COUPONS) {
                    BondRequest fixed = new BondRequest("FIXED_RATE", FACE, BigDecimal.valueOf(coupon),
                            frequency, ISSUE, SETTLEMENT, maturity3y, dayCount, "UNADJUSTED", "WEEKEND_ONLY",
                            false, null, null);
                    bonds.add(new PriceRequest(fixed, YIELD));
                }
                for (int term = 1; term <= 5; term++) {
                    BondRequest zero = new BondRequest("ZERO_COUPON", FACE, BigDecimal.ZERO,
                            frequency, ISSUE, SETTLEMENT, ISSUE.plusYears(term), dayCount, "UNADJUSTED",
                            "WEEKEND_ONLY", false, null, null);
                    bonds.add(new PriceRequest(zero, YIELD));
                }
            }
        }
        for (String dayCount : DAY_COUNTS) {
            for (double coupon : COUPONS) {
                List<BondRequest.RepaymentRequest> repayments = List.of(
                        new BondRequest.RepaymentRequest(ISSUE.plusYears(1), new BigDecimal("33")),
                        new BondRequest.RepaymentRequest(ISSUE.plusYears(2), new BigDecimal("33")),
                        new BondRequest.RepaymentRequest(ISSUE.plusYears(3), new BigDecimal("34")));
                BondRequest amortizing = new BondRequest("AMORTIZING", FACE, BigDecimal.valueOf(coupon),
                        1, ISSUE, SETTLEMENT, maturity3y, dayCount, "UNADJUSTED", "WEEKEND_ONLY",
                        false, null, repayments);
                bonds.add(new PriceRequest(amortizing, YIELD));
            }
        }
        return bonds;
    }

    // ----------------------------------------------------------------------------------------- STEP 4b

    @Test
    void fastModeReturns200WithFastHeader() throws Exception {
        mockMvc.perform(post("/price").param("mode", "fast")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":" + BOND + ",\"yield\":0.05}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Calc-Mode", "fast"))
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    @Test
    void referenceModeReturns200WithReferenceHeader() throws Exception {
        mockMvc.perform(post("/price").param("mode", "reference")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":" + BOND + ",\"yield\":0.05}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Calc-Mode", "reference"))
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    @Test
    void noModeDefaultsToReferenceHeader() throws Exception {
        mockMvc.perform(post("/price")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":" + BOND + ",\"yield\":0.05}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Calc-Mode", "reference"))
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    @Test
    void invalidModeReturns400WithErrorSchema() throws Exception {
        mockMvc.perform(post("/price").param("mode", "banana")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":" + BOND + ",\"yield\":0.05}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("mode must be 'reference' or 'fast'"))
                .andExpect(jsonPath("$.details").isArray());
    }

    // ----------------------------------------------------------------------------------------- STEP 4c

    @Test
    void fastModeBatchWithOneInvalidItemReturnsPartialFailureInOrder() throws Exception {
        String valid = "{\"bond\":" + BOND + ",\"yield\":0.05}";
        String invalid = "{\"bond\":null,\"yield\":0.05}";
        mockMvc.perform(post("/price/batch").param("mode", "fast")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[" + valid + "," + invalid + "," + valid + "]}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Calc-Mode", "fast"))
                .andExpect(jsonPath("$.status").value("PARTIAL_FAILURE"))
                .andExpect(jsonPath("$.items[0].index").value(0))
                .andExpect(jsonPath("$.items[0].status").value("SUCCESS"))
                .andExpect(jsonPath("$.items[1].index").value(1))
                .andExpect(jsonPath("$.items[1].status").value("ERROR"))
                .andExpect(jsonPath("$.items[1].error").isNotEmpty())
                .andExpect(jsonPath("$.items[2].index").value(2))
                .andExpect(jsonPath("$.items[2].status").value("SUCCESS"));
    }

    // ----------------------------------------------------------------------------------------- STEP 4d

    @Test
    void printsThroughputForReferenceAndFastModes() {
        int n = 100_000;
        List<PriceRequest> requests = new ArrayList<>(n);
        BondRequest bond = new BondRequest("FIXED_RATE", FACE, new BigDecimal("0.05"), 1, ISSUE, SETTLEMENT,
                ISSUE.plusYears(2), "ACT/ACT-ISDA", "UNADJUSTED", "WEEKEND_ONLY", false, null, null);
        for (int i = 0; i < n; i++) {
            requests.add(new PriceRequest(bond, YIELD));
        }

        for (CalcMode mode : new CalcMode[] {CalcMode.REFERENCE, CalcMode.FAST}) {
            long startNanos = System.nanoTime();
            BatchPriceResponse response = service.priceBatch(requests, mode);
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            assertEquals(n, response.items().size(), "batch must return one item per request");
            long safeMs = Math.max(elapsedMs, 1L);
            double bondsPerSec = n / (safeMs / 1000.0);
            System.out.println(String.format(Locale.ROOT,
                    "FAST_MODE_RESULT mode=%s N=%d elapsedMs=%d bondsPerSec=%.1f",
                    mode.label(), n, elapsedMs, bondsPerSec));
        }
    }
}
