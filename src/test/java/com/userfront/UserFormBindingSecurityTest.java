package com.userfront;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import com.userfront.dao.RoleDao;
import com.userfront.dao.UserDao;
import com.userfront.domain.User;
import com.userfront.domain.security.Role;

// Regression tests for mass assignment onto the User entity through the signup and profile forms
@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class UserFormBindingSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RoleDao roleDao;

    @Autowired
    private UserDao userDao;

    @BeforeEach
    void seedUserRole() {
        if (roleDao.findByName("ROLE_USER") == null) {
            Role role = new Role();
            role.setRoleId(1);
            role.setName("ROLE_USER");
            roleDao.save(role);
        }
    }

    private User signUp(String username) throws Exception {
        mockMvc.perform(post("/signup")
                        .param("firstName", "First")
                        .param("lastName", "Last")
                        .param("phone", "555-0100")
                        .param("email", username + "@example.com")
                        .param("username", username)
                        .param("password", username + "-pass"))
                .andExpect(redirectedUrl("/"));
        return userDao.findByUsername(username);
    }

    @Test
    void signupWithExistingUserIdCreatesNewUserAndLeavesVictimUntouched() throws Exception {
        User victim = signUp("idvictim");

        mockMvc.perform(post("/signup")
                .param("userId", victim.getUserId().toString())
                .param("firstName", "Mallory")
                .param("lastName", "Attacker")
                .param("phone", "555-0199")
                .param("email", "idattacker@example.com")
                .param("username", "idattacker")
                .param("password", "attacker-pass"));

        User victimAfter = userDao.findById(victim.getUserId()).orElseThrow(AssertionError::new);
        assertThat(victimAfter.getUsername()).isEqualTo("idvictim");
        assertThat(victimAfter.getEmail()).isEqualTo("idvictim@example.com");
        assertThat(victimAfter.getPassword()).isEqualTo(victim.getPassword());

        User attacker = userDao.findByUsername("idattacker");
        assertThat(attacker).isNotNull();
        assertThat(attacker.getUserId()).isNotEqualTo(victim.getUserId());
    }

    @Test
    void signupWithUserParameterDoesNotLoadOrChangeStoredUser() throws Exception {
        User victim = signUp("paramvictim");

        MockHttpServletResponse response = mockMvc.perform(post("/signup")
                        .param("user", victim.getUserId().toString())
                        .param("password", "$2a$12$attackerChosenHashattackerChosenHashattackerChosenHa"))
                .andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString())
                .contains("id=\"username\"")
                .doesNotContain("paramvictim@example.com")
                .doesNotContain(victim.getPassword())
                .doesNotContain("$2a$12$attackerChosenHash");

        User victimAfter = userDao.findById(victim.getUserId()).orElseThrow(AssertionError::new);
        assertThat(victimAfter.getPassword()).isEqualTo(victim.getPassword());
        assertThat(victimAfter.getUsername()).isEqualTo("paramvictim");
    }

    @Test
    void profileUpdateOnlyChangesTheLoggedInUser() throws Exception {
        User victim = signUp("profvictim");
        signUp("profattacker");

        MockHttpSession session = (MockHttpSession) mockMvc
                .perform(formLogin("/index").user("profattacker").password("profattacker-pass"))
                .andExpect(redirectedUrl("/userFront"))
                .andReturn().getRequest().getSession();

        mockMvc.perform(post("/user/profile").session(session)
                .param("user", victim.getUserId().toString())
                .param("firstName", "Hacked")
                .param("lastName", "Hacked")
                .param("phone", "555-0666")
                .param("email", "hacked1@example.com"));
        assertThat(userDao.findByUsername("profattacker").getEmail()).isEqualTo("hacked1@example.com");

        mockMvc.perform(post("/user/profile").session(session)
                .param("username", "profvictim")
                .param("firstName", "Hacked")
                .param("lastName", "Hacked")
                .param("phone", "555-0666")
                .param("email", "hacked2@example.com"));

        User victimAfter = userDao.findById(victim.getUserId()).orElseThrow(AssertionError::new);
        assertThat(victimAfter.getFirstName()).isEqualTo("First");
        assertThat(victimAfter.getEmail()).isEqualTo("profvictim@example.com");
        assertThat(victimAfter.getPassword()).isEqualTo(victim.getPassword());

        User attackerAfter = userDao.findByUsername("profattacker");
        assertThat(attackerAfter.getFirstName()).isEqualTo("Hacked");
        assertThat(attackerAfter.getEmail()).isEqualTo("hacked2@example.com");
    }
}
