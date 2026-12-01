package com.userfront.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.text.SimpleDateFormat;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.userfront.dao.AppointmentDao;
import com.userfront.domain.Appointment;

class AppointmentControllerTest extends ControllerTestSupport {

    @Autowired
    private AppointmentDao appointmentDao;

    @Test
    void createFormHasBlankAppointment() throws Exception {
        mockMvc.perform(get("/appointment/create").with(customer()))
                .andExpect(status().isOk())
                .andExpect(view().name("appointment"))
                .andExpect(model().attribute("appointment", hasProperty("id", nullValue())))
                .andExpect(model().attribute("dateString", ""));
    }

    @Test
    void createStoresAppointmentForSignedInUser() throws Exception {
        mockMvc.perform(post("/appointment/create").with(customer())
                        .param("dateString", "2027-03-15 10:30")
                        .param("location", "Chicago")
                        .param("description", "Mortgage consultation"))
                .andExpect(redirectedUrl("/userFront"));

        flushAndClear();
        List<Appointment> appointments = (List<Appointment>) appointmentDao.findAll();
        assertThat(appointments).hasSize(1);
        Appointment saved = appointments.get(0);
        assertThat(saved.getUser().getUsername()).isEqualTo(USERNAME);
        assertThat(saved.getLocation()).isEqualTo("Chicago");
        assertThat(saved.getDescription()).isEqualTo("Mortgage consultation");
        assertThat(saved.isConfirmed()).isFalse();
        assertThat(saved.getDate().getTime()).isEqualTo(new SimpleDateFormat("yyyy-MM-dd hh:mm").parse("2027-03-15 10:30").getTime());
    }

    // The ParseException is swallowed by RequestFilter, which leaves an empty 200
    @Test
    void createRejectsUnparseableDate() throws Exception {
        mockMvc.perform(post("/appointment/create").with(customer())
                        .param("dateString", "next tuesday")
                        .param("location", "Chicago"))
                .andExpect(status().isOk())
                .andExpect(redirectedUrl(null))
                .andExpect(content().string(""));

        flushAndClear();
        assertThat(appointmentDao.findAll()).isEmpty();
    }
}
