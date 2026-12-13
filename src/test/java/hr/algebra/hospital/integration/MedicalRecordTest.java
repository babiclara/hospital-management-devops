package hr.algebra.hospital.integration;

import hr.algebra.hospital.domain.Appointment;
import hr.algebra.hospital.domain.AppointmentStatus;
import hr.algebra.hospital.domain.Doctor;
import hr.algebra.hospital.domain.Patient;
import hr.algebra.hospital.repository.AppointmentRepository;
import hr.algebra.hospital.repository.DoctorRepository;
import hr.algebra.hospital.repository.MedicalRecordRepository;
import hr.algebra.hospital.repository.PatientRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MedicalRecordTest extends IntegrationTestBase {

    @Autowired
    MedicalRecordRepository records;
    @Autowired
    AppointmentRepository appointments;
    @Autowired
    PatientRepository patients;
    @Autowired
    DoctorRepository doctors;

    @Test
    @WithMockUser(username = "dr.horvat", roles = "DOCTOR")
    @DisplayName("a doctor writes up a visit and it shows on the patient's page")
    void doctorWritesUpAVisit() throws Exception {
        Appointment appointment = appointment(1);

        mvc.perform(post("/records").with(csrf())
                   .param("appointmentId", appointment.getId().toString())
                   .param("visitDate", "2030-02-01")
                   .param("diagnosis", "Seasonal flu")
                   .param("notes", "Rest and fluids"))
           .andExpect(status().is3xxRedirection())
           .andExpect(redirectedUrl("/records"));

        assertThat(records.findByAppointmentId(appointment.getId())).isPresent();

        mvc.perform(get("/patients/" + appointment.getPatient().getId()))
           .andExpect(content().string(containsString("Seasonal flu")));
    }

    @Test
    @WithMockUser(username = "dr.horvat", roles = "DOCTOR")
    @DisplayName("a record without a diagnosis is refused")
    void diagnosisIsRequired() throws Exception {
        Appointment appointment = appointment(2);
        long before = records.count();

        mvc.perform(post("/records").with(csrf())
                   .param("appointmentId", appointment.getId().toString())
                   .param("visitDate", "2030-02-02")
                   .param("diagnosis", ""))
           .andExpect(status().isOk())
           .andExpect(view().name("records/form"))
           .andExpect(model().attributeHasFieldErrors("form", "diagnosis"));

        assertThat(records.count()).isEqualTo(before);
    }

    @Test
    @WithMockUser(username = "dr.horvat", roles = "DOCTOR")
    @DisplayName("an appointment can only be written up once")
    void oneRecordPerAppointment() throws Exception {
        Appointment appointment = appointment(3);

        mvc.perform(post("/records").with(csrf())
                   .param("appointmentId", appointment.getId().toString())
                   .param("visitDate", "2030-02-03")
                   .param("diagnosis", "First write up"))
           .andExpect(status().is3xxRedirection());

        long before = records.count();

        mvc.perform(post("/records").with(csrf())
                   .param("appointmentId", appointment.getId().toString())
                   .param("visitDate", "2030-02-03")
                   .param("diagnosis", "Second write up"))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("already has a record")));

        assertThat(records.count()).isEqualTo(before);
    }

    @Test
    @WithMockUser(username = "dr.horvat", roles = "DOCTOR")
    @DisplayName("the form stops offering an appointment once it has a record")
    void writtenUpAppointmentsLeaveTheForm() throws Exception {
        Appointment appointment = appointment(7);
        String id = appointment.getId().toString();

        mvc.perform(get("/records/new"))
           .andExpect(status().isOk())
           .andExpect(model().attribute("appointments",
                   hasItem(hasProperty("id", equalTo(appointment.getId())))));

        mvc.perform(post("/records").with(csrf())
                   .param("appointmentId", id)
                   .param("visitDate", "2030-03-01")
                   .param("diagnosis", "Written up"))
           .andExpect(status().is3xxRedirection());

        mvc.perform(get("/records/new"))
           .andExpect(status().isOk())
           .andExpect(model().attribute("appointments",
                   not(hasItem(hasProperty("id", equalTo(appointment.getId()))))));
    }

    @Test
    @WithMockUser(username = "receptionist", roles = "RECEPTIONIST")
    @DisplayName("a receptionist cannot reach the records at all")
    void receptionistIsRefused() throws Exception {
        mvc.perform(get("/records")).andExpect(status().isForbidden());
        mvc.perform(get("/records/new")).andExpect(status().isForbidden());
        mvc.perform(post("/records").with(csrf())
                   .param("appointmentId", "1")
                   .param("visitDate", "2030-02-04")
                   .param("diagnosis", "Should not be saved"))
           .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "dr.horvat", roles = "DOCTOR")
    @DisplayName("the export downloads a csv of the doctor's own records")
    void exportDownloadsOwnRecords() throws Exception {
        Appointment mine = appointment(5);

        mvc.perform(post("/records").with(csrf())
                   .param("appointmentId", mine.getId().toString())
                   .param("visitDate", "2030-02-05")
                   .param("diagnosis", "Mine to export"))
           .andExpect(status().is3xxRedirection());

        String csv = mvc.perform(get("/records/export"))
                        .andExpect(status().isOk())
                        .andExpect(header().string("Content-Disposition",
                                containsString("attachment; filename=\"records-horvat.csv\"")))
                        .andReturn().getResponse().getContentAsString();

        assertThat(csv).startsWith("visit_date,patient,date_of_birth,diagnosis,notes");
        assertThat(csv).contains("Mine to export");
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("an administrator cannot reach the export")
    void administratorCannotExport() throws Exception {
        mvc.perform(get("/records/export")).andExpect(status().isForbidden());
    }

    private Appointment appointment(int day) {
        Doctor horvat = doctors.findByActiveTrueOrderByLastNameAsc().stream()
                .filter(d -> d.getLastName().equals("Horvat"))
                .findFirst()
                .orElseThrow();

        Patient patient = new Patient();
        patient.setFirstName("Zapis");
        patient.setLastName("Pacijent" + day);
        patient.setDateOfBirth(LocalDate.of(1975, 6, 6));
        patients.save(patient);

        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(horvat);
        appointment.setScheduledAt(LocalDateTime.of(2030, 2, day, 10, 0));
        appointment.setReason("Visit to write up");
        appointment.setStatus(AppointmentStatus.COMPLETED);
        return appointments.saveAndFlush(appointment);
    }
}
