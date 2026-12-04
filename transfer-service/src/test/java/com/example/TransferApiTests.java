package com.example;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

// "test": in-memory H2 and FakeAccountsClient instead of the shared DB and accounts-service
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional // each test rolls back, so balances start at 1000 / 2000
class TransferApiTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    FakeAccountsClient accounts;

    @BeforeEach
    void resetBalances() {
        accounts.reset();   // 123 = 1000.00, 456 = 2000.00
    }

    private MvcResult postTransfer(String json) throws Exception {
        return mvc.perform(post("/api/v1/transfers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)).andReturn();
    }

    @Test
    void transferSucceeds_201_withLocationAndRequestId() throws Exception {
        mvc.perform(post("/api/v1/transfers")
                        .header("X-Request-Id", "test-req-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccount":"123","toAccount":"456","amount":250.00}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Request-Id", "test-req-1"))
                .andExpect(header().string("Location", notNullValue()))
                .andExpect(jsonPath("$.transactionId").isNotEmpty())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.amount").value(250.00));

        mvc.perform(get("/api/v1/accounts/123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(750.00));
        mvc.perform(get("/api/v1/accounts/456"))
                .andExpect(jsonPath("$.balance").value(2250.00));
    }

    @Test
    void createdTransferCanBeFetched_200() throws Exception {
        MvcResult created = postTransfer("""
                {"fromAccount":"123","toAccount":"456","amount":10}""");
        String id = JsonPath.read(created.getResponse().getContentAsString(), "$.transactionId");

        mvc.perform(get("/api/v1/transfers/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value(id))
                .andExpect(jsonPath("$.fromAccount").value("123"));
    }

    @Test
    void unknownAccount_404() throws Exception {
        mvc.perform(post("/api/v1/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccount":"999","toAccount":"456","amount":10}"""))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("Account 999 not found"))
                .andExpect(jsonPath("$.instance").value("/api/v1/transfers"))
                .andExpect(jsonPath("$.requestId").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void insufficientBalance_422() throws Exception {
        mvc.perform(post("/api/v1/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccount":"123","toAccount":"456","amount":5000}"""))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_BALANCE"));

        mvc.perform(get("/api/v1/accounts/123")).andExpect(jsonPath("$.balance").value(1000.00));
    }

    @Test
    void sameAccount_400() throws Exception {
        mvc.perform(post("/api/v1/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccount":"123","toAccount":"123","amount":10}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_TRANSFER"));
    }

    @Test
    void invalidFields_400_listsEachField() throws Exception {
        mvc.perform(post("/api/v1/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccount":"","toAccount":"456","amount":-5}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("fromAccount")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("amount")));
    }

    @Test
    void nonNumericAmount_400_malformed() throws Exception {
        mvc.perform(post("/api/v1/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccount":"123","toAccount":"456","amount":"abc"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"));
    }

    @Test
    void unknownTransfer_404() throws Exception {
        mvc.perform(get("/api/v1/transfers/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("TRANSFER_NOT_FOUND"));
    }

    @Test
    void wrongMethod_405_and_wrongMediaType_415() throws Exception {
        mvc.perform(put("/api/v1/transfers").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.errorCode").value("METHOD_NOT_ALLOWED"));

        mvc.perform(post("/api/v1/transfers").contentType(MediaType.TEXT_PLAIN).content("hi"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.errorCode").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void unknownPath_404() throws Exception {
        mvc.perform(get("/api/v1/nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.instance", endsWith("/api/v1/nope")));
    }
}
