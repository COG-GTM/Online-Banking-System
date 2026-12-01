package com.userfront.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Date;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import com.userfront.dao.AppointmentDao;
import com.userfront.dao.PrimaryAccountDao;
import com.userfront.dao.PrimaryTransactionDao;
import com.userfront.dao.SavingsAccountDao;
import com.userfront.dao.SavingsTransactionDao;
import com.userfront.dao.UserDao;
import com.userfront.domain.Appointment;
import com.userfront.domain.PrimaryAccount;
import com.userfront.domain.PrimaryTransaction;
import com.userfront.domain.SavingsAccount;
import com.userfront.domain.SavingsTransaction;
import com.userfront.domain.User;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class AdminResourceTest {

    private static final String USERNAME = "adminresourceuser";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserDao userDao;

    @Autowired
    private PrimaryAccountDao primaryAccountDao;

    @Autowired
    private SavingsAccountDao savingsAccountDao;

    @Autowired
    private PrimaryTransactionDao primaryTransactionDao;

    @Autowired
    private SavingsTransactionDao savingsTransactionDao;

    @Autowired
    private AppointmentDao appointmentDao;

    private Long appointmentId;

    private Long otherAppointmentId;

    @BeforeEach
    void seed() {
        if (userDao.findByUsername(USERNAME) == null) {
            PrimaryAccount primary = new PrimaryAccount();
            primary.setAccountNumber(11223101);
            primary.setAccountBalance(new BigDecimal("100.00"));
            primary = primaryAccountDao.save(primary);
            primaryTransactionDao.save(new PrimaryTransaction(new Date(), "Deposit to Primary Account", "Account",
                    "Finished", 100, primary.getAccountBalance(), primary));

            SavingsAccount savings = new SavingsAccount();
            savings.setAccountNumber(11223102);
            savings.setAccountBalance(new BigDecimal("40.00"));
            savings = savingsAccountDao.save(savings);
            savingsTransactionDao.save(new SavingsTransaction(new Date(), "Deposit to savings Account", "Account",
                    "Finished", 40, savings.getAccountBalance(), savings));

            User user = new User();
            user.setUsername(USERNAME);
            user.setPassword("not-a-real-hash");
            user.setFirstName("Admin");
            user.setLastName("Resource");
            user.setEmail("admin.resource@example.com");
            user.setPhone("555-0101");
            user.setPrimaryAccount(primary);
            user.setSavingsAccount(savings);
            user = userDao.save(user);

            otherAppointmentId = saveAppointment(user, "Airport branch", "Card replacement");
            appointmentId = saveAppointment(user, "Main branch", "Open a savings account");
        } else {
            otherAppointmentId = findAppointmentId("Airport branch");
            appointmentId = findAppointmentId("Main branch");
        }
    }

    private Long saveAppointment(User user, String location, String description) {
        Appointment appointment = new Appointment();
        appointment.setDate(new Date());
        appointment.setLocation(location);
        appointment.setDescription(description);
        appointment.setUser(user);
        return appointmentDao.save(appointment).getId();
    }

    private Long findAppointmentId(String location) {
        return appointmentDao.findAll().stream()
                .filter(a -> location.equals(a.getLocation()))
                .findFirst().get().getId();
    }

    @Test
    void anonymousRequestIsRedirectedToLogin() throws Exception {
        mockMvc.perform(get("/api/user/all"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(username = "customer", roles = "USER")
    void nonAdminIsForbidden() throws Exception {
        mockMvc.perform(get("/api/user/all")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/appointment/all")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminListsUsers() throws Exception {
        mockMvc.perform(get("/api/user/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username", hasItem(USERNAME)));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminListsUserTransactions() throws Exception {
        mockMvc.perform(get("/api/user/primary/transaction").param("username", USERNAME))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].description").value("Deposit to Primary Account"))
                .andExpect(jsonPath("$[0].amount").value(100.0));

        mockMvc.perform(get("/api/user/savings/transaction").param("username", USERNAME))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].description").value("Deposit to savings Account"))
                .andExpect(jsonPath("$[0].amount").value(40.0));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminDisablesAndEnablesUser() throws Exception {
        mockMvc.perform(get("/api/user/{username}/disable", USERNAME)).andExpect(status().isOk());
        assertThat(userDao.findByUsername(USERNAME).isEnabled()).isFalse();

        mockMvc.perform(get("/api/user/{username}/enable", USERNAME)).andExpect(status().isOk());
        assertThat(userDao.findByUsername(USERNAME).isEnabled()).isTrue();
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminListsAppointments() throws Exception {
        mockMvc.perform(get("/api/appointment/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].location", hasItem("Main branch")))
                .andExpect(jsonPath("$[*].description", hasItem("Open a savings account")));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminConfirmsAppointment() throws Exception {
        mockMvc.perform(get("/api/appointment/{id}/confirm", appointmentId)).andExpect(status().isOk());

        assertThat(appointmentDao.findById(appointmentId)).get()
                .extracting(Appointment::isConfirmed).isEqualTo(true);
        assertThat(appointmentDao.findById(otherAppointmentId)).get()
                .extracting(Appointment::isConfirmed).isEqualTo(false);
    }
}
