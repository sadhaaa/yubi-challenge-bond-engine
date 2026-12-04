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

@SpringBootTest
@AutoConfigureMockMvc
class BondControllerTest {
    @Autowired private MockMvc mockMvc;

    private static final String BOND = "{\"bondType\":\"FIXED_RATE\",\"faceValue\":100,\"couponRate\":0.05,\"couponFrequency\":1,\"issueDate\":\"2024-01-01\",\"settlementDate\":\"2024-01-01\",\"maturityDate\":\"2026-01-01\",\"dayCountConvention\":\"ACT/ACT-ISDA\",\"businessDayConvention\":\"UNADJUSTED\",\"calendar\":\"WEEKEND_ONLY\"}";

    @Test
    void pricesBondAndReturnsCleanDirtyAndAccruedValues() throws Exception {
        mockMvc.perform(post("/price").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":" + BOND + ",\"yield\":0.05}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonNumberCloseTo("$.dirtyPrice", 100.0, 0.0))
                .andExpect(jsonNumberCloseTo("$.cleanPrice", 100.0, 0.0))
                .andExpect(jsonNumberCloseTo("$.accruedInterest", 0.0, 0.0));
    }

    @Test
    void pricesBatchAndKeepsItemsInInputOrder() throws Exception {
        String invalid = "{\"bond\":null,\"yield\":0.05}";
        String valid = "{\"bond\":" + BOND + ",\"yield\":0.05}";
        mockMvc.perform(post("/price/batch").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[" + valid + "," + invalid + "," + valid + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PARTIAL_FAILURE"))
                .andExpect(jsonPath("$.items[0].index").value(0))
                .andExpect(jsonPath("$.items[0].status").value("SUCCESS"))
                .andExpect(jsonPath("$.items[1].index").value(1))
                .andExpect(jsonPath("$.items[1].status").value("ERROR"))
                .andExpect(jsonPath("$.items[2].index").value(2))
                .andExpect(jsonPath("$.items[2].status").value("SUCCESS"));
    }

    @Test
    void batchReturnsPerItemErrorWhenCoreRejectsSettlementBeforeIssueDate() throws Exception {
        String invalidBond = BOND.replace("\"settlementDate\":\"2024-01-01\"",
                "\"settlementDate\":\"2023-12-31\"");
        String validItem = "{\"bond\":" + BOND + ",\"yield\":0.05}";
        String invalidItem = "{\"bond\":" + invalidBond + ",\"yield\":0.05}";
        mockMvc.perform(post("/price/batch").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[" + validItem + "," + invalidItem + "," + validItem + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PARTIAL_FAILURE"))
                .andExpect(jsonPath("$.items[0].index").value(0))
                .andExpect(jsonPath("$.items[0].status").value("SUCCESS"))
                .andExpect(jsonPath("$.items[1].index").value(1))
                .andExpect(jsonPath("$.items[1].status").value("ERROR"))
                .andExpect(jsonPath("$.items[1].error").value(org.hamcrest.Matchers.containsString("settlementDate")))
                .andExpect(jsonPath("$.items[2].index").value(2))
                .andExpect(jsonPath("$.items[2].status").value("SUCCESS"));
    }

    @Test
    void calculatesYieldFromDirtyPrice() throws Exception {
        String zeroCoupon = BOND.replace("FIXED_RATE", "ZERO_COUPON").replace("0.05,\"couponFrequency", "0,\"couponFrequency");
        mockMvc.perform(post("/yield").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":" + zeroCoupon + ",\"price\":90.702947,\"basis\":\"DIRTY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonNumberCloseTo("$.yield", 0.05, 0.00001));
    }

    @Test
    void returnsRiskMeasuresForBond() throws Exception {
        mockMvc.perform(post("/risk").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":" + BOND + ",\"yield\":0.05}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonNumberCloseTo("$.macaulayDuration", 1.952381, 0.000001))
                .andExpect(jsonNumberCloseTo("$.modifiedDuration", 1.859410, 0.000001))
                .andExpect(jsonNumberCloseTo("$.convexity", 5.269410, 0.00001))
                .andExpect(jsonNumberCloseTo("$.dv01", 0.0185941, 0.0000001));
    }

    @Test
    void estimatesPriceElasticity() throws Exception {
        mockMvc.perform(post("/elasticity").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prices\":[10,20,40],\"quantities\":[40,20,10]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonNumberCloseTo("$.elasticity", -1.0, 1.0e-12))
                .andExpect(jsonNumberCloseTo("$.rSquared", 1.0, 1.0e-12));
    }
}
