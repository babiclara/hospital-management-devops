package hr.algebra.hospital.integration;

import hr.algebra.hospital.domain.Patient;
import hr.algebra.hospital.repository.PatientRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WithMockUser(username = "receptionist", roles = "RECEPTIONIST")
class PatientManagementTest extends IntegrationTestBase {

    @Autowired
    PatientRepository patients;

    @Test
    @DisplayName("the patient list shows the seeded patients")
    void listShowsPatients() throws Exception {
        mvc.perform(get("/patients"))
           .andExpect(status().isOk())
           .andExpect(view().name("patients/list"))
           .andExpect(content().string(org.hamcrest.Matchers.containsString("Marić")));
    }

    @Test
    @DisplayName("registering a patient saves them and shows them in the list")
    void registerPatient() throws Exception {
        long before = patients.count();

        mvc.perform(post("/patients").with(csrf())
                   .param("firstName", "Nikola")
                   .param("lastName", "Testić")
                   .param("dateOfBirth", "1990-05-20")
                   .param("email", "nikola.testic@example.com")
                   .param("phone", "+385 91 000 1111")
                   .param("addressLine", "Zagrebačka 1")
                   .param("city", "Zagreb")
                   .param("postalCode", "10000"))
           .andExpect(status().is3xxRedirection())
           .andExpect(redirectedUrl("/patients"));

        assertThat(patients.count()).isEqualTo(before + 1);

        mvc.perform(get("/patients"))
           .andExpect(content().string(org.hamcrest.Matchers.containsString("Testić")));
    }

    @Test
    @DisplayName("a patient with no last name is rejected and the form comes back")
    void invalidPatientIsRejected() throws Exception {
        long before = patients.count();

        mvc.perform(post("/patients").with(csrf())
                   .param("firstName", "Nolast")
                   .param("lastName", "")
                   .param("dateOfBirth", "1990-05-20"))
           .andExpect(status().isOk())
           .andExpect(view().name("patients/form"))
           .andExpect(model().attributeHasFieldErrors("patient", "lastName"));

        assertThat(patients.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("a date of birth in the future is rejected")
    void futureDateOfBirthRejected() throws Exception {
        mvc.perform(post("/patients").with(csrf())
                   .param("firstName", "Future")
                   .param("lastName", "Person")
                   .param("dateOfBirth", java.time.LocalDate.now().plusYears(1).toString()))
           .andExpect(status().isOk())
           .andExpect(model().attributeHasFieldErrors("patient", "dateOfBirth"));
    }

    @Test
    @DisplayName("editing a patient keeps the same id")
    void editKeepsTheSameId() throws Exception {
        Patient p = new Patient();
        p.setFirstName("Edit");
        p.setLastName("Me");
        p.setDateOfBirth(java.time.LocalDate.of(1970, 1, 1));
        p.setPhone("111");
        Long id = patients.save(p).getId();

        mvc.perform(post("/patients/" + id).with(csrf())
                   .param("firstName", "Edit")
                   .param("lastName", "Me")
                   .param("dateOfBirth", "1970-01-01")
                   .param("phone", "999 999"))
           .andExpect(status().is3xxRedirection())
           .andExpect(redirectedUrl("/patients"));

        Patient reloaded = patients.findById(id).orElseThrow();
        assertThat(reloaded.getId()).isEqualTo(id);
        assertThat(reloaded.getPhone()).isEqualTo("999 999");
    }
}
