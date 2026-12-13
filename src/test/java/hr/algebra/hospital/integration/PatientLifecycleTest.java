package hr.algebra.hospital.integration;

import hr.algebra.hospital.domain.Appointment;
import hr.algebra.hospital.domain.Patient;
import hr.algebra.hospital.repository.AppointmentRepository;
import hr.algebra.hospital.repository.PatientRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PatientLifecycleTest extends IntegrationTestBase {

    @Autowired
    PatientRepository patients;
    @Autowired
    AppointmentRepository appointments;

    @Test
    @WithMockUser(username = "receptionist", roles = "RECEPTIONIST")
    @DisplayName("deactivating a patient keeps the record and its appointments")
    void deactivatingKeepsEverything() throws Exception {
        Patient patient = patients.findAll().stream()
                .filter(p -> p.getLastName().equals("Marić"))
                .findFirst().orElseThrow();
        List<Appointment> before = appointments.findByPatientIdOrderByScheduledAtDesc(patient.getId());
        assertThat(before).isNotEmpty();

        mvc.perform(post("/patients/" + patient.getId() + "/active").with(csrf())
                   .param("active", "false"))
           .andExpect(status().is3xxRedirection())
           .andExpect(redirectedUrl("/patients"));

        Patient reloaded = patients.findById(patient.getId()).orElseThrow();
        assertThat(reloaded.isActive()).isFalse();
        assertThat(reloaded.getFullName()).isEqualTo(patient.getFullName());

        List<Appointment> after = appointments.findByPatientIdOrderByScheduledAtDesc(patient.getId());
        assertThat(after).hasSameSizeAs(before);
        assertThat(after).allSatisfy(a -> assertThat(a.getPatient().getId()).isEqualTo(patient.getId()));
    }

    @Test
    @WithMockUser(username = "receptionist", roles = "RECEPTIONIST")
    @DisplayName("a deactivated patient leaves the list and the booking form, then comes back")
    void deactivatedPatientIsNotOfferedThenReturns() throws Exception {
        Patient patient = newPatient("Odlazi", "Pacijentica");

        mvc.perform(post("/patients/" + patient.getId() + "/active").with(csrf())
                   .param("active", "false"))
           .andExpect(status().is3xxRedirection());

        mvc.perform(get("/patients"))
           .andExpect(content().string(not(containsString("Odlazi Pacijentica"))));
        mvc.perform(get("/appointments/new"))
           .andExpect(content().string(not(containsString("Odlazi Pacijentica"))));

        // Still findable when the list is asked for everyone.
        mvc.perform(get("/patients").param("includeInactive", "true"))
           .andExpect(content().string(containsString("Odlazi Pacijentica")))
           .andExpect(content().string(containsString("deactivated")));

        mvc.perform(post("/patients/" + patient.getId() + "/active").with(csrf())
                   .param("active", "true"))
           .andExpect(status().is3xxRedirection());

        mvc.perform(get("/appointments/new"))
           .andExpect(content().string(containsString("Odlazi Pacijentica")));
    }

    private Patient newPatient(String firstName, String lastName) {
        Patient patient = new Patient();
        patient.setFirstName(firstName);
        patient.setLastName(lastName);
        patient.setDateOfBirth(java.time.LocalDate.of(1990, 4, 4));
        return patients.saveAndFlush(patient);
    }
}
