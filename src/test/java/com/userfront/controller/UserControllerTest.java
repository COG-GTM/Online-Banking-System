package com.userfront.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;

import com.userfront.domain.User;

class UserControllerTest extends ControllerTestSupport {

    @Test
    void profileShowsSignedInUser() throws Exception {
        mockMvc.perform(get("/user/profile").with(customer()))
                .andExpect(status().isOk())
                .andExpect(view().name("profile"))
                .andExpect(model().attribute("user", hasProperty("username", is(USERNAME))))
                .andExpect(model().attribute("user", hasProperty("email", is("controller.user@example.com"))));
    }

    @Test
    void profileUpdateSavesChangedFields() throws Exception {
        mockMvc.perform(post("/user/profile").with(customer())
                        .param("username", USERNAME)
                        .param("firstName", "Updated")
                        .param("lastName", "Name")
                        .param("email", "updated.user@example.com")
                        .param("phone", "555-0202"))
                .andExpect(status().isOk())
                .andExpect(view().name("profile"))
                .andExpect(model().attribute("user", hasProperty("firstName", is("Updated"))));

        User saved = currentUser();
        assertThat(saved.getFirstName()).isEqualTo("Updated");
        assertThat(saved.getLastName()).isEqualTo("Name");
        assertThat(saved.getEmail()).isEqualTo("updated.user@example.com");
        assertThat(saved.getPhone()).isEqualTo("555-0202");
    }

    @Test
    void profileRequiresLogin() throws Exception {
        mockMvc.perform(get("/user/profile"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/index"));
    }
}
