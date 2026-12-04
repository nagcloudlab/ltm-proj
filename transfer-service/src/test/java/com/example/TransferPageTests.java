package com.example;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// "test": in-memory H2 and FakeAccountsClient instead of the shared DB and accounts-service
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TransferPageTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    FakeAccountsClient accounts;

    @BeforeEach
    void resetBalances() {
        accounts.reset();   // 123 = 1000.00, 456 = 2000.00
    }

    @Test
    void homePage_showsAccounts() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("home"))
                .andExpect(content().string(containsString("1,000.00")))
                .andExpect(content().string(containsString("2,000.00")));
    }

    @Test
    void transferPage_showsForm() throws Exception {
        mvc.perform(get("/transfer"))
                .andExpect(status().isOk())
                .andExpect(view().name("transfer"))
                .andExpect(content().string(containsString("name=\"fromAccount\"")));
    }

    @Test
    void validTransfer_redirectsToHistory_withFlash() throws Exception {
        mvc.perform(post("/transfer").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("fromAccount", "123").param("toAccount", "456").param("amount", "250"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/history"))
                .andExpect(flash().attribute("success", "Transferred 250.00 from 123 to 456."));

        mvc.perform(get("/history"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("250.00")))
                .andExpect(content().string(containsString("COMPLETED")));
    }

    @Test
    void invalidForm_400_showsFieldErrors() throws Exception {
        mvc.perform(post("/transfer").param("fromAccount", "").param("toAccount", "456").param("amount", "-5"))
                .andExpect(status().isBadRequest())
                .andExpect(view().name("transfer"))
                .andExpect(content().string(containsString("From account is required")))
                .andExpect(content().string(containsString("Amount must be greater than zero")));
    }

    @Test
    void unknownAccount_404_showsMessageOnForm() throws Exception {
        mvc.perform(post("/transfer").param("fromAccount", "999").param("toAccount", "456").param("amount", "10"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("transfer"))
                .andExpect(content().string(containsString("Account 999 not found")))
                .andExpect(content().string(containsString("value=\"999\"")));
    }

    @Test
    void insufficientBalance_422_showsMessageOnForm() throws Exception {
        mvc.perform(post("/transfer").param("fromAccount", "123").param("toAccount", "456").param("amount", "5000"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Insufficient balance in account 123")));
    }

    @Test
    void history_filtersByAccount() throws Exception {
        mvc.perform(post("/transfer").param("fromAccount", "123").param("toAccount", "456").param("amount", "1"));
        mvc.perform(get("/history").param("account", "777"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No transfers")))
                .andExpect(content().string(not(containsString("COMPLETED"))));
        mvc.perform(get("/history").param("account", "456"))
                .andExpect(content().string(containsString("COMPLETED")));
    }

    @Test
    void badPageParam_400_rendersHtmlErrorPage() throws Exception {
        mvc.perform(get("/history").param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(view().name("error"))
                .andExpect(content().string(containsString("Bad Request")));
    }
}
