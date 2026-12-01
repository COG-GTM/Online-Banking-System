package com.userfront.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.userfront.dao.UserDao;
import com.userfront.domain.User;

class HomeControllerTest extends ControllerTestSupport {

    @Autowired
    private UserDao userDao;

    @Test
    void rootRedirectsToIndex() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(redirectedUrl("/index"));
    }

    @Test
    void signupFormHasBlankUser() throws Exception {
        mockMvc.perform(get("/signup"))
                .andExpect(status().isOk())
                .andExpect(view().name("signup"))
                .andExpect(model().attribute("user", hasProperty("username", nullValue())));
    }

    @Test
    void signupWithTakenUsernameAndEmailFlagsBoth() throws Exception {
        long usersBefore = userDao.count();

        mockMvc.perform(post("/signup")
                        .param("username", USERNAME)
                        .param("email", "controller.user@example.com")
                        .param("password", "another-pass")
                        .param("firstName", "Dup")
                        .param("lastName", "User"))
                .andExpect(status().isOk())
                .andExpect(view().name("signup"))
                .andExpect(model().attribute("usernameExists", true))
                .andExpect(model().attribute("emailExists", true));

        assertThat(userDao.count()).isEqualTo(usersBefore);
    }

    @Test
    void signupWithTakenUsernameOnlyFlagsUsername() throws Exception {
        mockMvc.perform(post("/signup")
                        .param("username", USERNAME)
                        .param("email", "fresh.address@example.com")
                        .param("password", "another-pass"))
                .andExpect(status().isOk())
                .andExpect(view().name("signup"))
                .andExpect(model().attribute("usernameExists", true))
                .andExpect(model().attributeDoesNotExist("emailExists"));
    }

    @Test
    void signupWithNewUserCreatesAccounts() throws Exception {
        mockMvc.perform(post("/signup")
                        .param("username", "newcustomer")
                        .param("email", "new.customer@example.com")
                        .param("password", "new-pass")
                        .param("firstName", "New")
                        .param("lastName", "Customer")
                        .param("phone", "555-0303"))
                .andExpect(redirectedUrl("/"));

        User created = userDao.findByUsername("newcustomer");
        assertThat(created).isNotNull();
        assertThat(created.getPrimaryAccount()).isNotNull();
        assertThat(created.getSavingsAccount()).isNotNull();
        assertThat(created.getUserRoles()).extracting(ur -> ur.getRole().getName()).containsExactly("ROLE_USER");
    }
}
