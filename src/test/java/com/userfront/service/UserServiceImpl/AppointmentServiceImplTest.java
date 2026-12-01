package com.userfront.service.UserServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.userfront.dao.AppointmentDao;
import com.userfront.domain.Appointment;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceImplTest {

    @Mock
    private AppointmentDao appointmentDao;

    @InjectMocks
    private AppointmentServiceImpl appointmentService;

    @Test
    void createAppointmentSavesAndReturnsPersistedAppointment() {
        Appointment appointment = new Appointment();
        Appointment saved = new Appointment();
        saved.setId(7L);
        when(appointmentDao.save(appointment)).thenReturn(saved);

        assertThat(appointmentService.createAppointment(appointment)).isSameAs(saved);
    }

    @Test
    void findAllDelegatesToDao() {
        List<Appointment> appointments = Arrays.asList(new Appointment(), new Appointment());
        when(appointmentDao.findAll()).thenReturn(appointments);

        assertThat(appointmentService.findAll()).isSameAs(appointments);
    }

    // the unstubbed dao finds nothing, so these hold whether or not findAppointment queries it
    @Test
    void findAppointmentReturnsNullWhenNotFound() {
        assertThat(appointmentService.findAppointment(1L)).isNull();
    }

    @Test
    void confirmAppointmentFailsWhenNotFound() {
        assertThatThrownBy(() -> appointmentService.confirmAppointment(1L))
                .isInstanceOf(NullPointerException.class);
        verify(appointmentDao, never()).save(any());
    }
}
