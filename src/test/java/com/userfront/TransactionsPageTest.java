package com.userfront;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import com.userfront.dao.RoleDao;
import com.userfront.domain.security.Role;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class TransactionsPageTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RoleDao roleDao;

    @BeforeEach
    void seedUserRole() {
        if (roleDao.findByName("ROLE_USER") == null) {
            Role role = new Role();
            role.setRoleId(1);
            role.setName("ROLE_USER");
            roleDao.save(role);
        }
    }

    private MockHttpSession signUpWithActivity(String username) throws Exception {
        mockMvc.perform(post("/signup")
                        .param("firstName", "Sample")
                        .param("lastName", "User")
                        .param("phone", "555-0101")
                        .param("email", username + "@example.com")
                        .param("username", username)
                        .param("password", "sample-pass"))
                .andExpect(redirectedUrl("/"));

        MockHttpSession session = (MockHttpSession) mockMvc
                .perform(formLogin("/index").user(username).password("sample-pass"))
                .andExpect(redirectedUrl("/userFront"))
                .andReturn().getRequest().getSession();

        mockMvc.perform(post("/account/deposit").session(session).param("accountType", "Primary").param("amount", "500"));
        mockMvc.perform(post("/account/deposit").session(session).param("accountType", "Savings").param("amount", "50"));
        mockMvc.perform(post("/transfer/betweenAccounts").session(session)
                .param("transferFrom", "Primary").param("transferTo", "Savings").param("amount", "200"));
        mockMvc.perform(post("/transfer/betweenAccounts").session(session)
                .param("transferFrom", "Savings").param("transferTo", "Primary").param("amount", "20"));
        return session;
    }

    @Test
    void anonymousUserCannotSeeTransactions() throws Exception {
        mockMvc.perform(get("/transactions")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/transactions/export")).andExpect(status().is3xxRedirection());
    }

    @Test
    void listsAllTransactionsAcrossAccounts() throws Exception {
        MockHttpSession session = signUpWithActivity("txnlistuser");

        mockMvc.perform(get("/transactions").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("transactions"))
                .andExpect(model().attribute("transactions", hasSize(4)))
                .andExpect(model().attribute("totalCount", 4))
                .andExpect(content().string(containsString("Download CSV")));
    }

    @Test
    void filtersByAccountTypeAmountKeywordAndDate() throws Exception {
        MockHttpSession session = signUpWithActivity("txnfilteruser");

        mockMvc.perform(get("/transactions").session(session).param("account", "Savings"))
                .andExpect(model().attribute("transactions", hasSize(2)));
        mockMvc.perform(get("/transactions").session(session).param("type", "Transfer"))
                .andExpect(model().attribute("transactions", hasSize(1)));
        mockMvc.perform(get("/transactions").session(session).param("account", "savings"))
                .andExpect(model().attribute("transactions", hasSize(2)))
                .andExpect(content().string(containsString("<option value=\"Savings\" selected=\"selected\">")));
        mockMvc.perform(get("/transactions").session(session).param("minAmount", "100").param("maxAmount", "300"))
                .andExpect(model().attribute("transactions", hasSize(1)));
        mockMvc.perform(get("/transactions").session(session).param("keyword", "DEPOSIT"))
                .andExpect(model().attribute("transactions", hasSize(2)));
        mockMvc.perform(get("/transactions").session(session)
                        .param("from", LocalDate.now().plusDays(1).toString()))
                .andExpect(model().attribute("transactions", hasSize(0)))
                .andExpect(content().string(containsString("No transactions match these filters.")));
        mockMvc.perform(get("/transactions").session(session)
                        .param("account", "All").param("type", "All")
                        .param("from", LocalDate.now().toString()).param("to", LocalDate.now().toString())
                        .param("minAmount", "").param("maxAmount", "").param("keyword", ""))
                .andExpect(model().attribute("transactions", hasSize(4)));
    }

    @Test
    void exportsFilteredTransactionsAsCsv() throws Exception {
        MockHttpSession session = signUpWithActivity("txncsvuser");

        String csv = mockMvc.perform(get("/transactions/export").session(session).param("account", "Primary"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString(".csv")))
                .andReturn().getResponse().getContentAsString();

        String[] lines = csv.split("\r\n");
        assertThat(lines[0]).isEqualTo("Date,Account,Description,Type,Status,Amount,Available Balance");
        assertThat(lines).hasSize(3);
        assertThat(csv).contains("Primary,Deposit to Primary Account,Account,Finished,500.00,500.00");
        assertThat(csv).contains("Between account transfer from Primary to Savings,Account,Finished,200.00,300.00");
        assertThat(csv).doesNotContain(",Savings,");
    }
}
