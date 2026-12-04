package com.example.accounts;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.example.accounts.model.Account;
import com.example.accounts.repository.AccountRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountsApiTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    AccountRepository repository;

    @BeforeEach
    void seed() {
        repository.deleteAll();
        repository.save(new Account("123", new BigDecimal("1000.00"), null));
        repository.save(new Account("456", new BigDecimal("2000.00"), null));
    }

    private ResultActions move(String from, String to, String amount) throws Exception {
        return mvc.perform(post("/api/v1/fund-movements").contentType(MediaType.APPLICATION_JSON)
                .content("{\"fromAccount\":\"" + from + "\",\"toAccount\":\"" + to + "\",\"amount\":" + amount + "}"));
    }

    @Test
    void listAndGet() throws Exception {
        mvc.perform(get("/api/v1/accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/v1/accounts/123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1000.00));
    }

    @Test
    void unknownAccount_404() throws Exception {
        mvc.perform(get("/api/v1/accounts/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_NOT_FOUND"));
    }

    @Test
    void moveFunds_debitsAndCreditsTogether() throws Exception {
        move("123", "456", "250.00")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from.balance").value(750.00))
                .andExpect(jsonPath("$.to.balance").value(2250.00));
    }

    @Test
    void moveFunds_insufficientBalance_422_nothingChanges() throws Exception {
        move("123", "456", "5000")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_BALANCE"));
        mvc.perform(get("/api/v1/accounts/456")).andExpect(jsonPath("$.balance").value(2000.00));
    }

    @Test
    void moveFunds_unknownAccount_404() throws Exception {
        move("123", "999", "10")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_NOT_FOUND"));
    }

    @Test
    void moveFunds_sameAccount_400() throws Exception {
        move("123", "123", "10")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_TRANSFER"));
    }
}
