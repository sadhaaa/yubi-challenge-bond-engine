package api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
class RequestValidationTest {
    @Autowired private MockMvc mockMvc;

    private static final String VALID_BOND = "\"bondType\":\"FIXED_RATE\",\"faceValue\":100,\"couponRate\":0.05,\"couponFrequency\":1,\"issueDate\":\"2024-01-01\",\"settlementDate\":\"2024-01-01\",\"maturityDate\":\"2026-01-01\",\"dayCountConvention\":\"ACT/ACT-ISDA\",\"businessDayConvention\":\"UNADJUSTED\",\"calendar\":\"WEEKEND_ONLY\"";

    private void assertPriceError(String bond, String message) throws Exception {
        mockMvc.perform(post("/price").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":{" + bond + "},\"yield\":0.05}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(content().string("{\"status\":\"ERROR\",\"code\":\"VALIDATION_ERROR\",\"message\":\""
                        + message + "\",\"details\":[]}"));
    }

    @Test
    void rejectsNonPositiveFaceValue() throws Exception {
        assertPriceError(VALID_BOND.replace("\"faceValue\":100", "\"faceValue\":0"), "faceValue must be positive");
    }

    @Test
    void rejectsUnsupportedCouponFrequency() throws Exception {
        assertPriceError(VALID_BOND.replace("\"couponFrequency\":1", "\"couponFrequency\":3"),
                "couponFrequency must be one of [1, 2, 4, 12]");
    }

    @Test
    void rejectsMaturityNotAfterSettlement() throws Exception {
        assertPriceError(VALID_BOND.replace("\"maturityDate\":\"2026-01-01\"", "\"maturityDate\":\"2024-01-01\""),
                "maturityDate must be after settlementDate");
    }

    @Test
    void rejectsInvalidDayCountAndListsAllowedValues() throws Exception {
        assertPriceError(VALID_BOND.replace("ACT/ACT-ISDA", "BAD"),
                "dayCountConvention is invalid; allowed values: [30/360US, 30E/360, ACT/360, ACT/365F, ACT/ACT-ISDA]");
    }

    @Test
    void rejectsInvalidBusinessDayConventionAndListsAllowedValues() throws Exception {
        assertPriceError(VALID_BOND.replace("UNADJUSTED", "BAD"),
                "businessDayConvention is invalid; allowed values: [UNADJUSTED, FOLLOWING, MODIFIED_FOLLOWING, PRECEDING]");
    }

    @Test
    void rejectsMissingRequiredField() throws Exception {
        assertPriceError(VALID_BOND.replace("\"couponRate\":0.05,", ""), "couponRate is required");
    }
}
