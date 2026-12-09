package hr.algebra.hospital.unit;

import hr.algebra.hospital.domain.Appointment;
import hr.algebra.hospital.domain.AppointmentStatus;
import hr.algebra.hospital.domain.Doctor;
import hr.algebra.hospital.domain.Patient;
import hr.algebra.hospital.repository.AppointmentRepository;
import hr.algebra.hospital.service.AppointmentService;
import hr.algebra.hospital.service.SchedulingConflictException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AppointmentRuleTest {

    private static final LocalDateTime SLOT = LocalDateTime.of(2027, 3, 4, 9, 30);

    private AppointmentRepository repository;
    private AppointmentService service;

    @BeforeEach
    void setUp() {
        repository = mock(AppointmentRepository.class);
        service = new AppointmentService(repository, new SimpleMeterRegistry());
    }

    @Test
    @DisplayName("a free slot is booked")
    void freeSlotIsBooked() {
        Appointment appointment = appointment(SLOT);
        when(repository.findClash(7L, SLOT, null)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(appointment)).thenReturn(appointment);

        assertThat(service.schedule(appointment)).isSameAs(appointment);
        verify(repository).saveAndFlush(appointment);
    }

    @Test
    @DisplayName("a taken slot is refused and nothing is written")
    void takenSlotIsRefused() {
        Appointment appointment = appointment(SLOT);
        when(repository.findClash(7L, SLOT, null)).thenReturn(Optional.of(appointment(SLOT)));

        assertThatThrownBy(() -> service.schedule(appointment))
                .isInstanceOf(SchedulingConflictException.class);

        verify(repository, never()).saveAndFlush(any());
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("the refusal names the doctor and the time")
    void refusalIsReadable() {
        Appointment appointment = appointment(SLOT);
        when(repository.findClash(7L, SLOT, null)).thenReturn(Optional.of(appointment(SLOT)));

        assertThatThrownBy(() -> service.schedule(appointment))
                .hasMessageContaining("Ivan Horvat")
                .hasMessageContaining("4 March 2027")
                .hasMessageContaining("09:30");
    }

    @Test
    @DisplayName("a cancelled appointment is not checked against the doctor's slots")
    void cancelledAppointmentSkipsTheCheck() {
        Appointment appointment = appointment(SLOT);
        appointment.setStatus(AppointmentStatus.CANCELLED);
        when(repository.saveAndFlush(appointment)).thenReturn(appointment);

        service.schedule(appointment);

        verify(repository, never()).findClash(any(), any(), any());
    }

    private Appointment appointment(LocalDateTime at) {
        Doctor doctor = new Doctor();
        doctor.setId(7L);
        doctor.setFirstName("Ivan");
        doctor.setLastName("Horvat");

        Patient patient = new Patient();
        patient.setId(3L);
        patient.setFirstName("Marko");
        patient.setLastName("Marić");

        Appointment appointment = new Appointment();
        appointment.setDoctor(doctor);
        appointment.setPatient(patient);
        appointment.setScheduledAt(at);
        appointment.setReason("Check-up");
        return appointment;
    }
}
