package com.userfront.erica;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.userfront.dao.BillDao;
import com.userfront.dao.DebitCardDao;
import com.userfront.dao.EricaAuditEventDao;
import com.userfront.dao.PrimaryTransactionDao;
import com.userfront.dao.RoleDao;
import com.userfront.dao.UserDao;
import com.userfront.domain.EricaAuditEvent;
import com.userfront.domain.PrimaryTransaction;
import com.userfront.domain.User;
import com.userfront.domain.security.Role;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class EricaApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private RoleDao roleDao;
    @Autowired private UserDao userDao;
    @Autowired private DebitCardDao debitCardDao;
    @Autowired private BillDao billDao;
    @Autowired private PrimaryTransactionDao primaryTransactionDao;
    @Autowired private EricaAuditEventDao auditEventDao;
    @Autowired private ObjectMapper objectMapper;

    @BeforeEach
    void seedUserRole() {
        if (roleDao.findByName("ROLE_USER") == null) {
            Role role = new Role();
            role.setRoleId(1);
            role.setName("ROLE_USER");
            roleDao.save(role);
        }
    }

    private String signUp() throws Exception {
        String username = "erica" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/signup").with(csrf())
                        .param("firstName", "Avery")
                        .param("lastName", "Tester")
                        .param("phone", "555-0100")
                        .param("email", username + "@example.com")
                        .param("username", username)
                        .param("password", "sample-pass"))
                .andExpect(status().is3xxRedirection());
        return username;
    }

    private MockHttpSession login(String username) throws Exception {
        return (MockHttpSession) mockMvc.perform(formLogin("/index").user(username).password("sample-pass"))
                .andReturn().getRequest().getSession();
    }

    private JsonNode ask(MockHttpSession session, String text) throws Exception {
        String json = mockMvc.perform(post("/erica/messages").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Collections.singletonMap("text", text))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json);
    }

    private static String confirmBody(String confirmationId) {
        return "{\"confirmed\":true,\"confirmationId\":\"" + confirmationId + "\"}";
    }

    private List<String> actionTypes(String correlationId) {
        return auditEventDao.findByCorrelationIdOrderByTimestampAsc(correlationId).stream()
                .map(EricaAuditEvent::getActionType).collect(Collectors.toList());
    }

    @Test
    void signupGivesTheCustomerADebitCardAndStarterBills() throws Exception {
        User user = userDao.findByUsername(signUp());
        assertThat(debitCardDao.findByUser(user)).isNotNull();
        assertThat(debitCardDao.findByUser(user).isLocked()).isFalse();
        assertThat(debitCardDao.findByUser(user).getLastFour()).matches("\\d{4}");
        Date from = Date.from(LocalDate.now().minusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
        Date to = Date.from(LocalDate.now().plusDays(30).atStartOfDay(ZoneId.systemDefault()).toInstant());
        assertThat(billDao.findByUserAndDueDateBetweenOrderByDueDateAsc(user, from, to)).hasSize(2);
    }

    @Test
    void dashboardRendersEricaWithCsrfToken() throws Exception {
        MockHttpSession session = login(signUp());
        mockMvc.perform(get("/userFront").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"erica-launcher\"")))
                .andExpect(content().string(containsString("data-csrf-token=")))
                .andExpect(content().string(containsString("Erica is a virtual financial assistant, not an actual person.")));
        mockMvc.perform(get("/account/primaryAccount").session(session))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("erica-launcher"))));
    }

    @Test
    void ericaRequiresSignIn() throws Exception {
        mockMvc.perform(get("/erica/insights")).andExpect(status().is3xxRedirection());
    }

    @Test
    void insightsComeFromTheCustomersOwnTransactionsAndBills() throws Exception {
        String username = signUp();
        MockHttpSession session = login(username);
        User user = userDao.findByUsername(username);
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now();
        double[] amounts = {15, 15, 24.99};
        for (int i = 0; i < amounts.length; i++) {
            Date date = Date.from(today.minusMonths(2 - i).atTime(9, 0).atZone(zone).toInstant());
            primaryTransactionDao.save(new PrimaryTransaction(date, "Transfer to recipient Streaming", "Transfer",
                    "Finished", amounts[i], BigDecimal.ZERO, user.getPrimaryAccount()));
        }

        String json = mockMvc.perform(get("/erica/insights").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.greeting", containsString("Avery")))
                .andExpect(jsonPath("$.stateKey").isNotEmpty())
                .andExpect(jsonPath("$.insights[*].intent", hasItem("SUBSCRIPTIONS")))
                .andExpect(jsonPath("$.insights[*].intent", hasItem("SPEND_PATH")))
                .andExpect(jsonPath("$.insights[*].intent", hasItem("BILL_REMINDERS")))
                .andReturn().getResponse().getContentAsString();
        String correlationId = objectMapper.readTree(json).get("correlationId").asText();
        assertThat(actionTypes(correlationId)).containsExactly("data_retrieval", "proactive_insight");

        JsonNode subs = ask(session, "Show my subscriptions and recurring charges");
        assertThat(subs.get("messages").get(0).asText())
                .isEqualTo("Your latest payment to Streaming was $24.99, higher than your usual $15.00.");

        JsonNode bills = ask(session, "Show my bill reminders");
        assertThat(bills.get("messages").get(0).asText()).startsWith("Electric utility: $84.20 due");

        String otherUser = signUp();
        MockHttpSession otherSession = login(otherUser);
        mockMvc.perform(get("/erica/insights").session(otherSession))
                .andExpect(jsonPath("$.insights[*].intent", org.hamcrest.Matchers.not(hasItem("SUBSCRIPTIONS"))));
    }

    @Test
    void lockMyDebitCardExplainsThenLocksOnlyAfterConfirmation() throws Exception {
        String username = signUp();
        MockHttpSession session = login(username);
        User user = userDao.findByUsername(username);
        String lastFour = debitCardDao.findByUser(user).getLastFour();

        JsonNode reply = ask(session, "Lock my debit card");
        assertThat(reply.get("intent").asText()).isEqualTo("LOCK_CARD");
        assertThat(reply.get("messages").get(0).asText()).contains("stop ATM withdrawals and most purchases");
        assertThat(reply.get("messages").get(1).asText()).contains("Recurring payments and some online transactions will continue");
        assertThat(reply.get("action").get("type").asText()).isEqualTo("LOCK_CARD");
        assertThat(reply.get("action").get("label").asText()).isEqualTo("Lock my card");
        assertThat(reply.get("action").get("confirmLabel").asText()).isEqualTo("Lock card ending in " + lastFour);
        assertThat(reply.get("quickReplies").toString()).contains("Routing number", "Pay a bill");
        assertThat(debitCardDao.findByUser(user).isLocked()).isFalse();
        String correlationId = reply.get("correlationId").asText();
        assertThat(actionTypes(correlationId))
                .containsExactly("intent_classification", "data_retrieval", "response_generation", "transaction_staged");
        String confirmLock = confirmBody(reply.get("action").get("confirmationId").asText());

        mockMvc.perform(post("/erica/card/lock").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content(confirmLock))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/erica/card/lock").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/erica/card/lock").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(confirmBody("not-the-staged-id")))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/erica/card/unlock").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(confirmLock))
                .andExpect(status().isConflict());
        assertThat(debitCardDao.findByUser(user).isLocked()).isFalse();

        String json = mockMvc.perform(post("/erica/card/lock").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(confirmLock))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0]", startsWith("Done. Your debit card ending in " + lastFour + " is locked.")))
                .andExpect(jsonPath("$.action.type").value("UNLOCK_CARD"))
                .andReturn().getResponse().getContentAsString();
        assertThat(debitCardDao.findByUser(user).isLocked()).isTrue();
        JsonNode locked = objectMapper.readTree(json);
        assertThat(locked.get("correlationId").asText()).isEqualTo(correlationId);
        assertThat(actionTypes(correlationId)).containsExactly("intent_classification", "data_retrieval",
                "response_generation", "transaction_staged", "transaction_executed", "transaction_executed", "transaction_staged");
        assertThat(auditEventDao.findByCorrelationIdOrderByTimestampAsc(correlationId).stream()
                .map(EricaAuditEvent::getOutcome).collect(Collectors.toList()))
                .containsExactly("SUCCESS", "SUCCESS", "SUCCESS", "STAGED", "AUTHORIZED", "EXECUTED", "STAGED");

        mockMvc.perform(post("/erica/card/lock").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(confirmLock))
                .andExpect(status().isConflict());

        String other = signUp();
        assertThat(debitCardDao.findByUser(userDao.findByUsername(other)).isLocked()).isFalse();

        mockMvc.perform(post("/erica/card/unlock").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(locked.get("action").get("confirmationId").asText())))
                .andExpect(status().isOk());
        assertThat(debitCardDao.findByUser(user).isLocked()).isFalse();
    }

    @Test
    void scriptedRepliesForRoutingNumberPayABillAndFallback() throws Exception {
        MockHttpSession session = login(signUp());

        JsonNode routing = ask(session, "Routing number");
        assertThat(routing.get("messages").get(0).asText()).isEqualTo("The routing number for your checking account is 026009593.");

        JsonNode pay = ask(session, "Pay a bill");
        assertThat(pay.get("link").get("href").asText()).isEqualTo("/transfer/recipient");
        assertThat(pay.get("link").get("label").asText()).isEqualTo("Add a payee");

        JsonNode fallback = ask(session, "book me a flight to Paris");
        assertThat(fallback.get("intent").asText()).isEqualTo("FALLBACK");
        assertThat(fallback.get("quickReplies").size()).isEqualTo(3);
        assertThat(actionTypes(fallback.get("correlationId").asText())).containsExactly("intent_classification", "fallback");
    }

    @Test
    void auditEventsCarryNoRawPii() throws Exception {
        String username = signUp();
        MockHttpSession session = login(username);

        JsonNode blocked = ask(session, "my card is 4111 1111 1111 1111");
        assertThat(blocked.get("intent").asText()).isEqualTo("PII_BLOCKED");
        String correlationId = blocked.get("correlationId").asText();
        assertThat(actionTypes(correlationId)).containsExactly("intent_classification", "guardrail_block");

        ask(session, "hi Avery here, what can you do");
        List<EricaAuditEvent> events = auditEventDao.findAllByOrderByTimestampAsc();
        assertThat(events).isNotEmpty();
        for (EricaAuditEvent e : events) {
            String all = String.join("|", String.valueOf(e.getInputRedacted()), String.valueOf(e.getOutputRedacted()),
                    String.valueOf(e.getCustomerRef()), String.valueOf(e.getSessionRef()));
            assertThat(all).doesNotContain("4111", username, "Avery", "Tester", "@example.com");
            assertThat(e.getModelInventoryId()).isNotBlank();
            assertThat(e.getSchemaVersion()).isEqualTo("1.0");
        }
        EricaAuditEvent classification = auditEventDao.findByCorrelationIdOrderByTimestampAsc(correlationId).get(0);
        assertThat(classification.getInputHash()).isNull();
        assertThat(classification.getInputRedacted()).contains("[NUMBER]");
        String helpCorrelation = ask(session, "help").get("correlationId").asText();
        assertThat(auditEventDao.findByCorrelationIdOrderByTimestampAsc(helpCorrelation).get(0).getInputHash()).hasSize(64);
    }

    @Test
    void rejectsEmptyAndOverlongMessages() throws Exception {
        MockHttpSession session = login(signUp());
        mockMvc.perform(post("/erica/messages").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"  \"}"))
                .andExpect(status().isBadRequest());
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 501; i++) {
            longText.append('a');
        }
        mockMvc.perform(post("/erica/messages").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"" + longText + "\"}"))
                .andExpect(status().isBadRequest());
        StringBuilder hugeText = new StringBuilder();
        for (int i = 0; i < 5000; i++) {
            hugeText.append('a');
        }
        mockMvc.perform(post("/erica/messages").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"" + hugeText + "\"}"))
                .andExpect(status().isPayloadTooLarge());
    }
}
