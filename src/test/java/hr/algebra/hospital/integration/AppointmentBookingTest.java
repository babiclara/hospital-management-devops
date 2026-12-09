package hr.algebra.hospital.integration;

import hr.algebra.hospital.domain.Appointment;
import hr.algebra.hospital.domain.AppointmentStatus;
import hr.algebra.hospital.domain.Doctor;
import hr.algebra.hospital.domain.Patient;
import hr.algebra.hospital.repository.AppointmentRepository;
import hr.algebra.hospital.repository.DoctorRepository;
import hr.algebra.hospital.repository.PatientRepository;
import hr.algebra.hospital.service.AppointmentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WithMockUser(username = "receptionist", roles = "RECEPTIONIST")
class AppointmentBookingTest extends IntegrationTestBase {

    @Autowired
    AppointmentRepository appointments;
    @Autowired
    PatientRepository patients;
    @Autowired
    DoctorRepository doctors;
    @Autowired
    AppointmentService service;

    @Test
    @DisplayName("a receptionist books a patient in and the appointment shows up")
    void bookingSucceeds() throws Exception {
        Patient patient = newPatient("Prva", "Rezervacija");
        Doctor doctor = doctors.findByActiveTrueOrderByLastNameAsc().getFirst();
        LocalDateTime slot = slot(1);

        mvc.perform(post("/appointments").with(csrf())
                   .param("patientId", patient.getId().toString())
                   .param("doctorId", doctor.getId().toString())
                   .param("scheduledAt", slot.toString())
                   .param("reason", "First consultation"))
           .andExpect(status().is3xxRedirection())
           .andExpect(redirectedUrl("/appointments"));

        Appointment saved = appointments.findByPatientIdOrderByScheduledAtDesc(patient.getId()).getFirst();
        assertThat(saved.getStatus()).isEqualTo(AppointmentStatus.SCHEDULED);
        assertThat(saved.getScheduledAt()).isEqualTo(slot);

        mvc.perform(get("/appointments"))
           .andExpect(content().string(containsString("First consultation")));

        mvc.perform(get("/patients/" + patient.getId()))
           .andExpect(content().string(containsString("First consultation")));
    }

    @Test
    @DisplayName("a booking with nothing filled in comes back with errors and saves nothing")
    void emptyBookingIsRejected() throws Exception {
        long before = appointments.count();

        mvc.perform(post("/appointments").with(csrf()))
           .andExpect(status().isOk())
           .andExpect(view().name("appointments/form"))
           .andExpect(model().attributeHasFieldErrors("form", "patientId", "doctorId", "scheduledAt", "reason"));

        assertThat(appointments.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("the same doctor cannot be booked twice at the same time")
    void doubleBookingIsRefused() throws Exception {
        Doctor doctor = doctors.findByActiveTrueOrderByLastNameAsc().getFirst();
        LocalDateTime slot = slot(2);

        book(newPatient("Prvi", "Pacijent"), doctor, slot, "Taken slot")
                .andExpect(status().is3xxRedirection());

        long before = appointments.count();

        book(newPatient("Drugi", "Pacijent"), doctor, slot, "Same slot again")
                .andExpect(status().isOk())
                .andExpect(view().name("appointments/form"))
                .andExpect(content().string(containsString("already has an appointment")))
                .andExpect(content().string(containsString(doctor.getFullName())));

        assertThat(appointments.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("cancelling an appointment frees the doctor's slot")
    void cancellingFreesTheSlot() throws Exception {
        Doctor doctor = doctors.findByActiveTrueOrderByLastNameAsc().getFirst();
        LocalDateTime slot = slot(3);

        book(newPatient("Otkazan", "Termin"), doctor, slot, "Will be cancelled")
                .andExpect(status().is3xxRedirection());

        Appointment booked = appointments.findByDoctorIdOrderByScheduledAtDesc(doctor.getId()).stream()
                .filter(a -> a.getScheduledAt().equals(slot))
                .findFirst()
                .orElseThrow();
        service.changeStatus(booked.getId(), AppointmentStatus.CANCELLED);

        book(newPatient("Novi", "Termin"), doctor, slot, "Slot was freed")
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/appointments"));
    }

    @Test
    @DisplayName("the database refuses a duplicate slot even when the service check is bypassed")
    void databaseConstraintHolds() {
        Doctor doctor = doctors.findByActiveTrueOrderByLastNameAsc().getFirst();
        LocalDateTime slot = slot(4);

        appointments.saveAndFlush(appointment(newPatient("Baza", "Jedan"), doctor, slot, "Direct write"));

        assertThatThrownBy(() -> appointments.saveAndFlush(
                appointment(newPatient("Baza", "Dva"), doctor, slot, "Direct write again")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private org.springframework.test.web.servlet.ResultActions book(
            Patient patient, Doctor doctor, LocalDateTime slot, String reason) throws Exception {
        return mvc.perform(post("/appointments").with(csrf())
                .param("patientId", patient.getId().toString())
                .param("doctorId", doctor.getId().toString())
                .param("scheduledAt", slot.toString())
                .param("reason", reason));
    }

    private Appointment appointment(Patient patient, Doctor doctor, LocalDateTime slot, String reason) {
        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setScheduledAt(slot);
        appointment.setReason(reason);
        return appointment;
    }

    private Patient newPatient(String firstName, String lastName) {
        Patient patient = new Patient();
        patient.setFirstName(firstName);
        patient.setLastName(lastName);
        patient.setDateOfBirth(LocalDate.of(1990, 1, 1));
        return patients.save(patient);
    }

    // Each test takes a slot of its own, so one test's booking never blocks another's.
    private LocalDateTime slot(int index) {
        return LocalDateTime.of(2030, 1, index + 1, 8, 0);
    }
}
