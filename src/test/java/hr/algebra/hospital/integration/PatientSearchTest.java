package hr.algebra.hospital.integration;

import hr.algebra.hospital.domain.Patient;
import hr.algebra.hospital.repository.PatientRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WithMockUser(username = "receptionist", roles = "RECEPTIONIST")
class PatientSearchTest extends IntegrationTestBase {

    @Autowired
    PatientRepository patients;

    @Test
    @DisplayName("searching by last name finds the patient")
    void searchByLastName() throws Exception {
        mvc.perform(get("/patients").param("q", "Vuković"))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("Vuković")))
           .andExpect(content().string(not(containsString("Marić"))));
    }

    @Test
    @DisplayName("searching by first name finds the patient")
    void searchByFirstName() throws Exception {
        mvc.perform(get("/patients").param("q", "Ivana"))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("Jurić")));
    }

    @Test
    @DisplayName("the search ignores capitalisation")
    void searchIgnoresCase() throws Exception {
        mvc.perform(get("/patients").param("q", "mariĆ"))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("Marić")));
    }

    @Test
    @DisplayName("an empty search term returns every active patient")
    void emptyTermReturnsEveryone() throws Exception {
        mvc.perform(get("/patients").param("q", ""))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("Marić")))
           .andExpect(content().string(containsString("Jurić")))
           .andExpect(content().string(containsString("Vuković")));
    }

    @Test
    @DisplayName("a deactivated patient is hidden until they are asked for")
    void deactivatedPatientIsHidden() throws Exception {
        Patient gone = new Patient();
        gone.setFirstName("Hidden");
        gone.setLastName("Pacijent");
        gone.setDateOfBirth(LocalDate.of(1960, 4, 4));
        gone.setActive(false);
        patients.save(gone);

        mvc.perform(get("/patients").param("q", "Pacijent"))
           .andExpect(content().string(not(containsString("Hidden"))));

        mvc.perform(get("/patients").param("q", "Pacijent").param("includeInactive", "true"))
           .andExpect(content().string(containsString("Hidden")));
    }

    @Test
    @DisplayName("a search that matches nobody comes back empty")
    void noMatches() throws Exception {
        mvc.perform(get("/patients").param("q", "Nepostojeci"))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("No patients match that search")));
    }
}
