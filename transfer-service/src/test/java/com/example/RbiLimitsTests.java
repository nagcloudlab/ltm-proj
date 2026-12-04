package com.example;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * RBI UPI limits switched ON (they are off in application.properties):
 * minimum 1, maximum 500 per transfer, fee 2.
 */
// "test": in-memory H2 and FakeAccountsClient instead of the shared DB and accounts-service
@ActiveProfiles("test")
@SpringBootTest(properties = {
        "rbi.upi.limits.enabled=true",
        "rbi.upi.limits.minimum=1",
        "rbi.upi.limits.maximum=500",
        "rbi.upi.limits.fee=2"})
@AutoConfigureMockMvc
@Transactional
class RbiLimitsTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    FakeAccountsClient accounts;

    @BeforeEach
    void resetBalances() {
        accounts.reset();   // 123 = 1000.00, 456 = 2000.00
    }

    private ResultActions transfer(String amount) throws Exception {
        return mvc.perform(post("/api/v1/transfers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"fromAccount\":\"123\",\"toAccount\":\"456\",\"amount\":" + amount + "}"));
    }

    @Test
    void amountAboveMaximum_400() throws Exception {
        transfer("500.01")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_TRANSFER"))
                .andExpect(jsonPath("$.detail", containsString("greater than 500")));
        mvc.perform(get("/api/v1/accounts/123")).andExpect(jsonPath("$.balance").value(1000.00));
    }

    @Test
    void amountBelowMinimum_400() throws Exception {
        transfer("0.99")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("less than 1")));
    }

    @Test
    void senderPaysTheFee() throws Exception {
        transfer("250").andExpect(status().isCreated());
        // 1000 - 250 - 2 fee
        mvc.perform(get("/api/v1/accounts/123")).andExpect(jsonPath("$.balance").value(748.00));
    }

    @Test
    void feeCountsTowardsTheBalanceCheck_422() throws Exception {
        transfer("500").andExpect(status().isCreated());   // 1000 - 502 = 498 left
        transfer("497")                                      // 497 + 2 = 499 > 498
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_BALANCE"));
    }
}
