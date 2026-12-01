package com.userfront.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;

class AccountControllerTest extends ControllerTestSupport {

    @Test
    void depositFormHasEmptyFields() throws Exception {
        mockMvc.perform(get("/account/deposit").with(customer()))
                .andExpect(status().isOk())
                .andExpect(view().name("deposit"))
                .andExpect(model().attribute("accountType", ""))
                .andExpect(model().attribute("amount", ""));
    }

    @Test
    void withdrawFormHasEmptyFields() throws Exception {
        mockMvc.perform(get("/account/withdraw").with(customer()))
                .andExpect(status().isOk())
                .andExpect(view().name("withdraw"))
                .andExpect(model().attribute("accountType", ""))
                .andExpect(model().attribute("amount", ""));
    }

    @Test
    void withdrawFromPrimaryRecordsTransaction() throws Exception {
        deposit("Primary", "400");

        mockMvc.perform(post("/account/withdraw").with(customer())
                        .param("accountType", "Primary").param("amount", "150"))
                .andExpect(redirectedUrl("/userFront"));

        assertThat(currentUser().getPrimaryAccount().getAccountBalance()).isEqualByComparingTo("250");
        flushAndClear();
        mockMvc.perform(get("/account/primaryAccount").with(customer()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("primaryTransactionList", hasSize(2)));
    }

    @Test
    void withdrawFromSavingsRecordsTransaction() throws Exception {
        deposit("Savings", "300");

        mockMvc.perform(post("/account/withdraw").with(customer())
                        .param("accountType", "Savings").param("amount", "120"))
                .andExpect(redirectedUrl("/userFront"));

        assertThat(currentUser().getSavingsAccount().getAccountBalance()).isEqualByComparingTo("180");
        flushAndClear();
        mockMvc.perform(get("/account/savingsAccount").with(customer()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("savingsTransactionList", hasSize(2)));
    }

    @Test
    void withdrawFromUnknownAccountTypeChangesNothing() throws Exception {
        mockMvc.perform(post("/account/withdraw").with(customer())
                        .param("accountType", "Checking").param("amount", "50"))
                .andExpect(redirectedUrl("/userFront"));

        assertThat(currentUser().getPrimaryAccount().getAccountBalance()).isEqualByComparingTo("0");
        assertThat(currentUser().getSavingsAccount().getAccountBalance()).isEqualByComparingTo("0");
        flushAndClear();
        mockMvc.perform(get("/account/primaryAccount").with(customer()))
                .andExpect(model().attribute("primaryTransactionList", hasSize(0)));
    }

    private void deposit(String accountType, String amount) throws Exception {
        mockMvc.perform(post("/account/deposit").with(customer())
                        .param("accountType", accountType).param("amount", amount))
                .andExpect(redirectedUrl("/userFront"));
    }
}
