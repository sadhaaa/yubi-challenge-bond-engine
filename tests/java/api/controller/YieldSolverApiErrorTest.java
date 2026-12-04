package api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertFalse;

import core.instrument.BusinessDayConvention;
import core.instrument.FixedRateBond;
import core.pricing.BondPricer;
import core.solver.YieldSolverConfig;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** API-level tests for failures returned by the yield solver. */
@SpringBootTest
@AutoConfigureMockMvc
class YieldSolverApiErrorTest {
    @Autowired
    private MockMvc mockMvc;

    /** Verifies an unbracketable dirty price returns a JSON solver error without a stack trace. */
    @Test
    void returnsJsonErrorWithoutStackTraceWhenYieldCannotBeBracketed() throws Exception {
        FixedRateBond bond = new FixedRateBond(new BigDecimal("100"), new BigDecimal("0.05"), 1,
                LocalDate.parse("2024-01-01"), LocalDate.parse("2026-01-01"), LocalDate.parse("2024-01-01"),
                "ACT/ACT-ISDA", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY");
        BigDecimal yieldBeyondConfiguredRange = YieldSolverConfig.defaults(1).maximumYield().add(BigDecimal.ONE);
        BigDecimal priceOutsideConfiguredRange = BondPricer.price(bond, yieldBeyondConfiguredRange).dirtyPrice();
        String body = "{\"bond\":{\"bondType\":\"FIXED_RATE\",\"faceValue\":100,\"couponRate\":0.05,"
                + "\"couponFrequency\":1,\"issueDate\":\"2024-01-01\",\"settlementDate\":\"2024-01-01\","
                + "\"maturityDate\":\"2026-01-01\",\"dayCountConvention\":\"ACT/ACT-ISDA\","
                + "\"businessDayConvention\":\"UNADJUSTED\",\"calendar\":\"WEEKEND_ONLY\"},\"price\":"
                + priceOutsideConfiguredRange.toPlainString() + ",\"basis\":\"DIRTY\"}";
        mockMvc.perform(post("/yield").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.code").value("YIELD_SOLVER_ERROR"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString(
                        "target price is outside the configured yield bracket")))
                .andExpect(content().json("{\"status\":\"ERROR\",\"code\":\"YIELD_SOLVER_ERROR\",\"details\":[]}"))
                .andExpect(result -> {
                    String responseBody = result.getResponse().getContentAsString();
                    assertFalse(responseBody.contains("\"stackTrace\""));
                    assertFalse(Arrays.stream(responseBody.split("\\R"))
                            .anyMatch(line -> line.stripLeading().startsWith("at ")));
                    assertFalse(responseBody.contains("Exception"));
                    assertFalse(responseBody.contains("api."));
                    assertFalse(responseBody.contains("core."));
                });
    }
}
