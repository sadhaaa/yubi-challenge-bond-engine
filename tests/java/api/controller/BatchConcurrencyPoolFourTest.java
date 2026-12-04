package api.controller;

import static api.JsonResponseAssertions.jsonNumberCloseTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.math.BigDecimal;
import java.time.LocalDate;
import core.instrument.BusinessDayConvention;
import core.instrument.FixedRateBond;
import core.pricing.BondPricer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {"api.batch.pool-size=4", "api.batch.queue-capacity=64"})
@AutoConfigureMockMvc
class BatchConcurrencyPoolFourTest {
    @Autowired private MockMvc mockMvc;

    @Test
    void concurrentBatchRequestsReturnIdenticalResultsWithFourWorkers() throws Exception {
        String request = "{\"items\":[{\"bond\":{\"bondType\":\"FIXED_RATE\",\"faceValue\":100,\"couponRate\":0.05,\"couponFrequency\":1,\"issueDate\":\"2024-01-01\",\"settlementDate\":\"2024-01-01\",\"maturityDate\":\"2026-01-01\",\"dayCountConvention\":\"ACT/ACT-ISDA\",\"businessDayConvention\":\"UNADJUSTED\",\"calendar\":\"WEEKEND_ONLY\"},\"yield\":0.05}]}";
        List<String> responses = sendConcurrently(request);
        for (String response : responses) assertEquals(responses.getFirst(), response);
    }

    private BigDecimal expectedDirtyPriceFromCoreEngine() {
        FixedRateBond bond = new FixedRateBond(new BigDecimal("100"), new BigDecimal("0.05"), 1,
                LocalDate.parse("2024-01-01"), LocalDate.parse("2026-01-01"), LocalDate.parse("2024-01-01"),
                "ACT/ACT-ISDA", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY");
        return BondPricer.price(bond, new BigDecimal("0.05")).dirtyPrice();
    }

    private List<String> sendConcurrently(String request) throws Exception {
        try (ExecutorService workers = Executors.newFixedThreadPool(8)) {
            List<Future<String>> futures = new ArrayList<>();
            for (int index = 0; index < 8; index++) {
                futures.add(workers.submit(() -> {
                    MvcResult result = mockMvc.perform(post("/price/batch")
                                    .contentType(MediaType.APPLICATION_JSON).content(request))
                            .andExpect(status().isOk())
                            .andExpect(jsonNumberCloseTo("$.items[0].dirtyPrice",
                                    expectedDirtyPriceFromCoreEngine().doubleValue(), 0.0))
                            .andReturn();
                    return result.getResponse().getContentAsString();
                }));
            }
            List<String> responses = new ArrayList<>();
            for (Future<String> future : futures) responses.add(future.get());
            return responses;
        }
    }
}
