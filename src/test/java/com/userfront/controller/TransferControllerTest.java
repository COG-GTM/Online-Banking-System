package com.userfront.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

import com.userfront.dao.PrimaryAccountDao;
import com.userfront.dao.RecipientDao;
import com.userfront.dao.SavingsAccountDao;
import com.userfront.domain.PrimaryAccount;
import com.userfront.domain.SavingsAccount;
import com.userfront.domain.User;

class TransferControllerTest extends ControllerTestSupport {

    @Autowired
    private PrimaryAccountDao primaryAccountDao;

    @Autowired
    private SavingsAccountDao savingsAccountDao;

    @Autowired
    private RecipientDao recipientDao;

    @BeforeEach
    void fundAccounts() {
        User user = currentUser();
        PrimaryAccount primary = user.getPrimaryAccount();
        primary.setAccountBalance(new BigDecimal("1000"));
        primaryAccountDao.save(primary);
        SavingsAccount savings = user.getSavingsAccount();
        savings.setAccountBalance(new BigDecimal("500"));
        savingsAccountDao.save(savings);
    }

    @Test
    void betweenAccountsFormHasEmptyFields() throws Exception {
        mockMvc.perform(get("/transfer/betweenAccounts").with(customer()))
                .andExpect(status().isOk())
                .andExpect(view().name("betweenAccounts"))
                .andExpect(model().attribute("transferFrom", ""))
                .andExpect(model().attribute("transferTo", ""))
                .andExpect(model().attribute("amount", ""));
    }

    @Test
    void transferFromSavingsToPrimaryMovesFunds() throws Exception {
        mockMvc.perform(post("/transfer/betweenAccounts").with(customer())
                        .param("transferFrom", "Savings").param("transferTo", "Primary").param("amount", "125"))
                .andExpect(redirectedUrl("/userFront"));

        User user = currentUser();
        assertThat(user.getPrimaryAccount().getAccountBalance()).isEqualByComparingTo("1125");
        assertThat(user.getSavingsAccount().getAccountBalance()).isEqualByComparingTo("375");
        assertThat(user.getSavingsAccount().getSavingsTransactionList())
                .singleElement()
                .satisfies(t -> {
                    assertThat(t.getAmount()).isEqualTo(125.0);
                    assertThat(t.getAvailableBalance()).isEqualByComparingTo("375");
                });
    }

    // TransactionServiceImpl throws "Invalid Transfer"; RequestFilter swallows it and leaves an empty 200
    @Test
    void transferBetweenSameAccountIsRejected() throws Exception {
        mockMvc.perform(post("/transfer/betweenAccounts").with(customer())
                        .param("transferFrom", "Primary").param("transferTo", "Primary").param("amount", "10"))
                .andExpect(status().isOk())
                .andExpect(redirectedUrl(null))
                .andExpect(content().string(""));

        User user = currentUser();
        assertThat(user.getPrimaryAccount().getAccountBalance()).isEqualByComparingTo("1000");
        assertThat(user.getSavingsAccount().getAccountBalance()).isEqualByComparingTo("500");
    }

    @Test
    void recipientPageStartsEmpty() throws Exception {
        mockMvc.perform(get("/transfer/recipient").with(customer()))
                .andExpect(status().isOk())
                .andExpect(view().name("recipient"))
                .andExpect(model().attribute("recipientList", empty()))
                .andExpect(model().attribute("recipient", hasProperty("id", nullValue())));
    }

    @Test
    void savedRecipientCanBeListedEditedAndDeleted() throws Exception {
        saveRecipient("Jordan Payee");

        flushAndClear();
        assertThat(recipientDao.findByName("Jordan Payee").getUser().getUsername()).isEqualTo(USERNAME);

        mockMvc.perform(get("/transfer/recipient").with(customer()))
                .andExpect(model().attribute("recipientList", hasSize(1)));

        MvcResult editForm = mockMvc.perform(get("/transfer/recipient/edit").with(customer()).param("recipientName", "Jordan Payee"))
                .andExpect(status().isOk())
                .andExpect(view().name("recipient"))
                .andExpect(model().attribute("recipient", hasProperty("accountNumber", is("99887766"))))
                .andExpect(model().attribute("recipientList", hasSize(1)))
                .andReturn();

        Matcher hiddenId = Pattern.compile("name=\"id\" value=\"(\\d+)\"").matcher(editForm.getResponse().getContentAsString());
        assertThat(hiddenId.find()).as("edit form carries the recipient id").isTrue();
        Long recipientId = Long.valueOf(hiddenId.group(1));
        mockMvc.perform(post("/transfer/recipient/save").with(customer())
                        .param("id", recipientId.toString())
                        .param("name", "Jordan Payee")
                        .param("email", "payee@example.com")
                        .param("phone", "555-0199")
                        .param("accountNumber", "11223344")
                        .param("description", "Rent"))
                .andExpect(redirectedUrl("/transfer/recipient"));

        flushAndClear();
        assertThat(recipientDao.findAll()).singleElement()
                .satisfies(r -> {
                    assertThat(r.getId()).isEqualTo(recipientId);
                    assertThat(r.getAccountNumber()).isEqualTo("11223344");
                });

        mockMvc.perform(get("/transfer/recipient/delete").with(customer()).param("recipientName", "Jordan Payee"))
                .andExpect(status().isOk())
                .andExpect(view().name("recipient"))
                .andExpect(model().attribute("recipientList", empty()))
                .andExpect(model().attribute("recipient", hasProperty("id", nullValue())));

        flushAndClear();
        assertThat(recipientDao.findByName("Jordan Payee")).isNull();
    }

    @Test
    void toSomeoneElseFormListsRecipients() throws Exception {
        saveRecipient("Jordan Payee");

        mockMvc.perform(get("/transfer/toSomeoneElse").with(customer()))
                .andExpect(status().isOk())
                .andExpect(view().name("toSomeoneElse"))
                .andExpect(model().attribute("recipientList", hasSize(1)))
                .andExpect(model().attribute("accountType", ""));
    }

    @Test
    void toSomeoneElseDebitsPrimaryAccount() throws Exception {
        saveRecipient("Jordan Payee");

        mockMvc.perform(post("/transfer/toSomeoneElse").with(customer())
                        .param("recipientName", "Jordan Payee").param("accountType", "Primary").param("amount", "300"))
                .andExpect(redirectedUrl("/userFront"));

        User user = currentUser();
        assertThat(user.getPrimaryAccount().getAccountBalance()).isEqualByComparingTo("700");
        assertThat(user.getSavingsAccount().getAccountBalance()).isEqualByComparingTo("500");
        assertThat(user.getPrimaryAccount().getPrimaryTransactionList())
                .singleElement()
                .satisfies(t -> {
                    assertThat(t.getDescription()).isEqualTo("Transfer to recipient Jordan Payee");
                    assertThat(t.getAmount()).isEqualTo(300.0);
                });
        assertThat(user.getSavingsAccount().getSavingsTransactionList()).isEmpty();
    }

    @Test
    void toSomeoneElseDebitsSavingsAccount() throws Exception {
        saveRecipient("Jordan Payee");

        mockMvc.perform(post("/transfer/toSomeoneElse").with(customer())
                        .param("recipientName", "Jordan Payee").param("accountType", "Savings").param("amount", "200"))
                .andExpect(redirectedUrl("/userFront"));

        User user = currentUser();
        assertThat(user.getPrimaryAccount().getAccountBalance()).isEqualByComparingTo("1000");
        assertThat(user.getSavingsAccount().getAccountBalance()).isEqualByComparingTo("300");
        assertThat(user.getSavingsAccount().getSavingsTransactionList())
                .singleElement()
                .satisfies(t -> {
                    assertThat(t.getDescription()).isEqualTo("Transfer to recipient Jordan Payee");
                    assertThat(t.getAmount()).isEqualTo(200.0);
                });
        assertThat(user.getPrimaryAccount().getPrimaryTransactionList()).isEmpty();
    }

    private void saveRecipient(String name) throws Exception {
        mockMvc.perform(post("/transfer/recipient/save").with(customer())
                        .param("name", name)
                        .param("email", "payee@example.com")
                        .param("phone", "555-0199")
                        .param("accountNumber", "99887766")
                        .param("description", "Rent"))
                .andExpect(redirectedUrl("/transfer/recipient"));
    }
}
