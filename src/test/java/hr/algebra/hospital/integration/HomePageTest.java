package hr.algebra.hospital.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class HomePageTest extends IntegrationTestBase {

    @Test
    @WithMockUser(username = "receptionist", roles = "RECEPTIONIST")
    @DisplayName("the home page names the role in words, not as an authority object")
    void roleIsReadable() throws Exception {
        mvc.perform(get("/"))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("Receptionist")))
           .andExpect(content().string(not(containsString("ROLE_RECEPTIONIST"))))
           .andExpect(content().string(not(containsString("FactorGrantedAuthority"))));
    }

    @Test
    @WithMockUser(username = "receptionist", roles = "RECEPTIONIST")
    @DisplayName("a receptionist is not offered doctors or medical records")
    void receptionistSeesOnlyTheirSections() throws Exception {
        mvc.perform(get("/"))
           .andExpect(content().string(containsString("Patients")))
           .andExpect(content().string(containsString("Appointments")))
           .andExpect(content().string(not(containsString("Medical records"))))
           .andExpect(content().string(not(containsString("Doctors"))));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("an administrator is offered every section")
    void administratorSeesEverything() throws Exception {
        mvc.perform(get("/"))
           .andExpect(content().string(containsString("Administrator")))
           .andExpect(content().string(containsString("Patients")))
           .andExpect(content().string(containsString("Appointments")))
           .andExpect(content().string(containsString("Medical records")))
           .andExpect(content().string(containsString("Doctors")));
    }

    @Test
    @WithMockUser(username = "dr.horvat", roles = "DOCTOR")
    @DisplayName("a doctor is offered medical records but not the doctor register")
    void doctorSeesRecordsButNotTheRegister() throws Exception {
        mvc.perform(get("/"))
           .andExpect(content().string(containsString("Doctor")))
           .andExpect(content().string(containsString("Medical records")))
           .andExpect(content().string(not(containsString("<h2>Doctors</h2>"))));
    }
}
