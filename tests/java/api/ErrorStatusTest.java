package api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class ErrorStatusTest {
    @Autowired private MockMvc mockMvc;

    private static final String BOND = "{\"bondType\":\"FIXED_RATE\",\"faceValue\":100,\"couponRate\":0.05,\"couponFrequency\":1,\"issueDate\":\"2024-01-01\",\"settlementDate\":\"2024-01-01\",\"maturityDate\":\"2026-01-01\",\"dayCountConvention\":\"ACT/ACT-ISDA\",\"businessDayConvention\":\"UNADJUSTED\",\"calendar\":\"WEEKEND_ONLY\"}";

    @Test
    void getOnPriceReturns405WithErrorSchema() throws Exception {
        assertErrorSchema(mockMvc.perform(get("/price"))
                .andExpect(status().isMethodNotAllowed()));
    }

    @Test
    void postPriceWithTextPlainReturns415WithErrorSchema() throws Exception {
        assertErrorSchema(mockMvc.perform(post("/price")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("{\"bond\":" + BOND + ",\"yield\":0.05}"))
                .andExpect(status().isUnsupportedMediaType()));
    }

    @Test
    void getOnUnknownPathReturns404WithErrorSchema() throws Exception {
        assertErrorSchema(mockMvc.perform(get("/nope"))
                .andExpect(status().isNotFound()));
    }

    @Test
    void postPriceWithOutOfRangeFaceValueReturns400WithErrorSchema() throws Exception {
        String bond = BOND.replace("\"faceValue\":100", "\"faceValue\":1e999999999");
        assertErrorSchema(mockMvc.perform(post("/price")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bond\":" + bond + ",\"yield\":0.05}"))
                .andExpect(status().isBadRequest()));
    }

    private static void assertErrorSchema(ResultActions actions) throws Exception {
        actions.andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.code").exists())
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(content().string(not(containsString("Exception"))))
                .andExpect(content().string(not(containsString("at com."))));
    }
}
