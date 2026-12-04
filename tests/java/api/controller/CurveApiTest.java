package api.controller;

import static api.JsonResponseAssertions.jsonNumberCloseTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Controller tests for the curve pricing and z-spread endpoints covering 200, 400 and 422 cases. */
@SpringBootTest
@AutoConfigureMockMvc
class CurveApiTest {
    @Autowired private MockMvc mockMvc;

    private static final String BOND = "{\"bondType\":\"FIXED_RATE\",\"faceValue\":100,\"couponRate\":0.05,"
            + "\"couponFrequency\":1,\"issueDate\":\"2024-01-01\",\"settlementDate\":\"2024-01-01\","
            + "\"maturityDate\":\"2026-01-01\",\"dayCountConvention\":\"ACT/ACT-ISDA\","
            + "\"businessDayConvention\":\"UNADJUSTED\",\"calendar\":\"WEEKEND_ONLY\"}";

    private static final String CURVE = "[{\"tenorYears\":0.25,\"zeroRate\":0.03},"
            + "{\"tenorYears\":1,\"zeroRate\":0.035},{\"tenorYears\":2,\"zeroRate\":0.04},"
            + "{\"tenorYears\":5,\"zeroRate\":0.05}]";

    @Test
    void curvePriceReturnsOkWithDirtyCleanAndExtrapolationFlag() throws Exception {
        mockMvc.perform(post("/curve/price").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":" + BOND + ",\"curve\":" + CURVE + ",\"spread\":0.0025}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.dirtyPrice").isNumber())
                .andExpect(jsonPath("$.cleanPrice").isNumber())
                .andExpect(jsonPath("$.extrapolated").value(false));
    }

    @Test
    void curvePriceReturnsBadRequestWhenBondMissing() throws Exception {
        mockMvc.perform(post("/curve/price").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":null,\"curve\":" + CURVE + ",\"spread\":0.0025}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void curvePriceReturnsUnprocessableWhenEffectiveRateLeavesDomain() throws Exception {
        mockMvc.perform(post("/curve/price").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":" + BOND + ",\"curve\":" + CURVE + ",\"spread\":-5}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.code").value("CURVE_PRICING_ERROR"));
    }

    @Test
    void zSpreadReturnsOkWithSolvedSpread() throws Exception {
        mockMvc.perform(post("/spread/z").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":" + BOND + ",\"curve\":" + CURVE + ",\"price\":100.0,\"basis\":\"DIRTY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.method").isNotEmpty())
                .andExpect(jsonNumberCloseTo("$.zSpread", 0.0, 1.0));
    }

    @Test
    void zSpreadReturnsBadRequestWhenPriceMissing() throws Exception {
        mockMvc.perform(post("/spread/z").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":" + BOND + ",\"curve\":" + CURVE + ",\"basis\":\"DIRTY\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void zSpreadReturnsUnprocessableWhenTargetUnreachable() throws Exception {
        mockMvc.perform(post("/spread/z").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":" + BOND + ",\"curve\":" + CURVE + ",\"price\":1000000000,\"basis\":\"DIRTY\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.code").value("ZSPREAD_SOLVER_ERROR"));
    }
}
