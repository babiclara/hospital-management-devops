package hr.algebra.hospital.integration;

import hr.algebra.hospital.domain.Doctor;
import hr.algebra.hospital.repository.DoctorRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DoctorAdminTest extends IntegrationTestBase {

    @Autowired
    DoctorRepository doctors;

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("the list shows every doctor with specialization and status")
    void listShowsEveryDoctor() throws Exception {
        mvc.perform(get("/doctors"))
           .andExpect(status().isOk())
           .andExpect(view().name("doctors/list"))
           .andExpect(content().string(containsString("Horvat")))
           .andExpect(content().string(containsString("Cardiology")))
           .andExpect(content().string(containsString("Available")));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("an administrator adds a doctor")
    void administratorAddsADoctor() throws Exception {
        long before = doctors.count();

        mvc.perform(post("/doctors").with(csrf())
                   .param("firstName", "Nova")
                   .param("lastName", "Doktorica")
                   .param("specialization", "Pulmology")
                   .param("email", "nova.doktorica@example.com"))
           .andExpect(status().is3xxRedirection())
           .andExpect(redirectedUrl("/doctors"));

        assertThat(doctors.count()).isEqualTo(before + 1);
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("a doctor without a specialization is refused")
    void specializationIsRequired() throws Exception {
        long before = doctors.count();

        mvc.perform(post("/doctors").with(csrf())
                   .param("firstName", "Bez")
                   .param("lastName", "Specijalizacije")
                   .param("specialization", ""))
           .andExpect(status().isOk())
           .andExpect(view().name("doctors/form"))
           .andExpect(model().attributeHasFieldErrors("doctor", "specialization"));

        assertThat(doctors.count()).isEqualTo(before);
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("editing a doctor keeps the same id")
    void editingKeepsTheSameId() throws Exception {
        Doctor doctor = newDoctor("Uredi", "Me", "Rheumatology");

        mvc.perform(post("/doctors/" + doctor.getId()).with(csrf())
                   .param("firstName", "Uredi")
                   .param("lastName", "Me")
                   .param("specialization", "Oncology")
                   .param("phone", "555 111"))
           .andExpect(status().is3xxRedirection());

        Doctor reloaded = doctors.findById(doctor.getId()).orElseThrow();
        assertThat(reloaded.getId()).isEqualTo(doctor.getId());
        assertThat(reloaded.getSpecialization()).isEqualTo("Oncology");
        assertThat(reloaded.isActive()).isTrue();
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("the list can be filtered down to one specialization")
    void filterBySpecialization() throws Exception {
        mvc.perform(get("/doctors").param("specialization", "Dermatology"))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("Kovač")))
           .andExpect(content().string(not(containsString("Horvat"))));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("a deactivated doctor is kept but cannot be booked, and can come back")
    void deactivateAndReactivate() throws Exception {
        Doctor doctor = newDoctor("Odlazi", "Lijecnik", "Urology");

        mvc.perform(post("/doctors/" + doctor.getId() + "/active").with(csrf())
                   .param("active", "false"))
           .andExpect(status().is3xxRedirection());

        assertThat(doctors.findById(doctor.getId())).isPresent();
        assertThat(doctors.findByActiveTrueOrderByLastNameAsc())
                .noneMatch(d -> d.getId().equals(doctor.getId()));

        mvc.perform(get("/appointments/new"))
           .andExpect(content().string(not(containsString("Odlazi Lijecnik"))));

        mvc.perform(post("/doctors/" + doctor.getId() + "/active").with(csrf())
                   .param("active", "true"))
           .andExpect(status().is3xxRedirection());

        assertThat(doctors.findByActiveTrueOrderByLastNameAsc())
                .anyMatch(d -> d.getId().equals(doctor.getId()));
    }

    @Test
    @WithMockUser(username = "receptionist", roles = "RECEPTIONIST")
    @DisplayName("a receptionist cannot reach the doctor register")
    void receptionistIsRefused() throws Exception {
        mvc.perform(get("/doctors")).andExpect(status().isForbidden());
        mvc.perform(get("/doctors/new")).andExpect(status().isForbidden());
        mvc.perform(post("/doctors").with(csrf())
                   .param("firstName", "Ne")
                   .param("lastName", "Smije")
                   .param("specialization", "Cardiology"))
           .andExpect(status().isForbidden());
    }

    private Doctor newDoctor(String firstName, String lastName, String specialization) {
        Doctor doctor = new Doctor();
        doctor.setFirstName(firstName);
        doctor.setLastName(lastName);
        doctor.setSpecialization(specialization);
        return doctors.save(doctor);
    }
}
