package hr.algebra.hospital.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// One test per role, each asserting what the role may reach and what it may not.
// NFR-05: the refusals are server side, so they hold even though the navigation
// never shows the link.
class RoleAccessTest extends IntegrationTestBase {

    @Test
    @WithMockUser(username = "receptionist", roles = "RECEPTIONIST")
    @DisplayName("a receptionist gets patients and appointments, but no notes and no doctors")
    void receptionist() throws Exception {
        mvc.perform(get("/patients")).andExpect(status().isOk());
        mvc.perform(get("/patients/new")).andExpect(status().isOk());
        mvc.perform(get("/appointments")).andExpect(status().isOk());
        mvc.perform(get("/appointments/new")).andExpect(status().isOk());

        mvc.perform(get("/records")).andExpect(status().isForbidden());
        mvc.perform(get("/records/new")).andExpect(status().isForbidden());
        mvc.perform(get("/records/export")).andExpect(status().isForbidden());
        mvc.perform(get("/doctors")).andExpect(status().isForbidden());
        mvc.perform(get("/users")).andExpect(status().isForbidden());

        mvc.perform(get("/"))
           .andExpect(content().string(not(containsString("/records"))))
           .andExpect(content().string(not(containsString("/doctors"))))
           .andExpect(content().string(not(containsString("/users"))));
    }

    @Test
    @WithMockUser(username = "dr.horvat", roles = "DOCTOR")
    @DisplayName("a doctor gets their notes, but not the doctor register")
    void doctor() throws Exception {
        mvc.perform(get("/patients")).andExpect(status().isOk());
        mvc.perform(get("/appointments")).andExpect(status().isOk());
        mvc.perform(get("/records")).andExpect(status().isOk());
        mvc.perform(get("/records/new")).andExpect(status().isOk());
        mvc.perform(get("/records/export")).andExpect(status().isOk());

        mvc.perform(get("/doctors")).andExpect(status().isForbidden());
        mvc.perform(get("/doctors/new")).andExpect(status().isForbidden());
        mvc.perform(get("/users")).andExpect(status().isForbidden());

        mvc.perform(get("/"))
           .andExpect(content().string(containsString("/records")))
           .andExpect(content().string(not(containsString("/doctors"))))
           .andExpect(content().string(not(containsString("/users"))));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("an administrator gets the doctor register, but has no records to export")
    void administrator() throws Exception {
        mvc.perform(get("/patients")).andExpect(status().isOk());
        mvc.perform(get("/appointments")).andExpect(status().isOk());
        mvc.perform(get("/records")).andExpect(status().isOk());
        mvc.perform(get("/doctors")).andExpect(status().isOk());
        mvc.perform(get("/doctors/new")).andExpect(status().isOk());
        mvc.perform(get("/users")).andExpect(status().isOk());
        mvc.perform(get("/users/new")).andExpect(status().isOk());

        // The export is a doctor's own records, and an administrator has none.
        mvc.perform(get("/records/export")).andExpect(status().isForbidden());

        mvc.perform(get("/"))
           .andExpect(content().string(containsString("/doctors")))
           .andExpect(content().string(containsString("/users")));
    }

    @Test
    @DisplayName("an anonymous visitor is sent to the login page, not refused")
    void anonymous() throws Exception {
        mvc.perform(get("/patients")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/records")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/doctors")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/users")).andExpect(status().is3xxRedirection());
    }
}
