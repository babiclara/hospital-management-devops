package hr.algebra.hospital.integration;

import hr.algebra.hospital.domain.Appointment;
import hr.algebra.hospital.domain.Doctor;
import hr.algebra.hospital.repository.AppointmentRepository;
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

class DoctorOwnWorkTest extends IntegrationTestBase {

    @Autowired
    AppointmentRepository appointments;
    @Autowired
    DoctorRepository doctors;

    @Test
    @WithMockUser(username = "dr.horvat", roles = "DOCTOR")
    @DisplayName("Dr Horvat sees their own appointments and not Dr Kovač's")
    void horvatSeesOnlyTheirOwn() throws Exception {
        mvc.perform(get("/appointments"))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("Ivan Horvat")))
           .andExpect(content().string(not(containsString("Maja Kovač"))));
    }

    @Test
    @WithMockUser(username = "dr.kovac", roles = "DOCTOR")
    @DisplayName("Dr Kovač sees their own appointments and not Dr Horvat's")
    void kovacSeesOnlyTheirOwn() throws Exception {
        mvc.perform(get("/appointments"))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("Maja Kovač")))
           .andExpect(content().string(not(containsString("Ivan Horvat"))));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("an administrator is not a doctor, so they see everyone's")
    void administratorSeesEverything() throws Exception {
        mvc.perform(get("/appointments"))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("Ivan Horvat")))
           .andExpect(content().string(containsString("Maja Kovač")));
    }

    @Test
    @WithMockUser(username = "dr.kovac", roles = "DOCTOR")
    @DisplayName("reaching another doctor's appointment directly is refused")
    void anotherDoctorsAppointmentIsRefused() throws Exception {
        Appointment horvats = anAppointmentOf("Horvat");

        mvc.perform(get("/appointments/" + horvats.getId() + "/edit"))
           .andExpect(status().isForbidden());

        mvc.perform(post("/appointments/" + horvats.getId() + "/status").with(csrf())
                   .param("status", "CANCELLED"))
           .andExpect(status().isForbidden());

        Appointment unchanged = appointments.findById(horvats.getId()).orElseThrow();
        assertThat(unchanged.getStatus()).isEqualTo(horvats.getStatus());
    }

    @Test
    @WithMockUser(username = "dr.horvat", roles = "DOCTOR")
    @DisplayName("a doctor can open their own appointment")
    void ownAppointmentIsAllowed() throws Exception {
        Appointment mine = anAppointmentOf("Horvat");

        mvc.perform(get("/appointments/" + mine.getId() + "/edit"))
           .andExpect(status().isOk())
           .andExpect(view().name("appointments/form"));
    }

    private Appointment anAppointmentOf(String doctorLastName) {
        Doctor doctor = doctors.findAll().stream()
                .filter(d -> d.getLastName().equals(doctorLastName))
                .findFirst().orElseThrow();
        return appointments.findByDoctorIdOrderByScheduledAtDesc(doctor.getId()).stream()
                .findFirst().orElseThrow();
    }
}
