package hr.algebra.hospital.integration;

import hr.algebra.hospital.domain.Appointment;
import hr.algebra.hospital.domain.AppointmentStatus;
import hr.algebra.hospital.domain.Doctor;
import hr.algebra.hospital.domain.Patient;
import hr.algebra.hospital.repository.AppointmentRepository;
import hr.algebra.hospital.repository.DoctorRepository;
import hr.algebra.hospital.repository.PatientRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WithMockUser(username = "receptionist", roles = "RECEPTIONIST")
class AppointmentChangeTest extends IntegrationTestBase {

    @Autowired
    AppointmentRepository appointments;
    @Autowired
    PatientRepository patients;
    @Autowired
    DoctorRepository doctors;

    @Test
    @DisplayName("an appointment can be moved to a different time")
    void appointmentCanBeMoved() throws Exception {
        Appointment existing = existing(10);
        LocalDateTime moved = existing.getScheduledAt().plusHours(3);

        mvc.perform(post("/appointments/" + existing.getId()).with(csrf())
                   .param("patientId", existing.getPatient().getId().toString())
                   .param("doctorId", existing.getDoctor().getId().toString())
                   .param("scheduledAt", moved.toString())
                   .param("reason", existing.getReason()))
           .andExpect(status().is3xxRedirection())
           .andExpect(redirectedUrl("/appointments"));

        assertThat(appointments.findById(existing.getId()).orElseThrow().getScheduledAt()).isEqualTo(moved);
    }

    @Test
    @DisplayName("moving an appointment onto a taken slot is refused")
    void movingOntoATakenSlotIsRefused() throws Exception {
        Appointment first = existing(11);
        Appointment second = existing(12, first.getDoctor());

        mvc.perform(post("/appointments/" + second.getId()).with(csrf())
                   .param("patientId", second.getPatient().getId().toString())
                   .param("doctorId", first.getDoctor().getId().toString())
                   .param("scheduledAt", first.getScheduledAt().toString())
                   .param("reason", second.getReason()))
           .andExpect(status().isOk())
           .andExpect(view().name("appointments/form"))
           .andExpect(content().string(containsString("already has an appointment")));

        assertThat(appointments.findById(second.getId()).orElseThrow().getScheduledAt())
                .isEqualTo(second.getScheduledAt());
    }

    @Test
    @DisplayName("an appointment can be marked completed")
    void appointmentCanBeCompleted() throws Exception {
        Appointment existing = existing(13);

        mvc.perform(post("/appointments/" + existing.getId() + "/status").with(csrf())
                   .param("status", "COMPLETED"))
           .andExpect(status().is3xxRedirection());

        assertThat(appointments.findById(existing.getId()).orElseThrow().getStatus())
                .isEqualTo(AppointmentStatus.COMPLETED);
    }

    @Test
    @DisplayName("cancelling an appointment frees the slot for a new booking")
    void cancellingFreesTheSlot() throws Exception {
        Appointment existing = existing(14);

        mvc.perform(post("/appointments/" + existing.getId() + "/status").with(csrf())
                   .param("status", "CANCELLED"))
           .andExpect(status().is3xxRedirection());

        assertThat(appointments.findById(existing.getId()).orElseThrow().getStatus())
                .isEqualTo(AppointmentStatus.CANCELLED);

        mvc.perform(post("/appointments").with(csrf())
                   .param("patientId", newPatient().getId().toString())
                   .param("doctorId", existing.getDoctor().getId().toString())
                   .param("scheduledAt", existing.getScheduledAt().toString())
                   .param("reason", "Took the freed slot"))
           .andExpect(status().is3xxRedirection())
           .andExpect(redirectedUrl("/appointments"));
    }

    private Appointment existing(int day) {
        return existing(day, doctors.findByActiveTrueOrderByLastNameAsc().getFirst());
    }

    private Appointment existing(int day, Doctor doctor) {
        Appointment appointment = new Appointment();
        appointment.setPatient(newPatient());
        appointment.setDoctor(doctor);
        appointment.setScheduledAt(LocalDateTime.of(2031, 5, day, 9, 0));
        appointment.setReason("Existing visit");
        return appointments.saveAndFlush(appointment);
    }

    private Patient newPatient() {
        Patient patient = new Patient();
        patient.setFirstName("Izmjena");
        patient.setLastName("Termina");
        patient.setDateOfBirth(LocalDate.of(1980, 3, 3));
        return patients.save(patient);
    }
}
