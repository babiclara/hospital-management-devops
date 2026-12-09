package hr.algebra.hospital.integration;

import hr.algebra.hospital.domain.Appointment;
import hr.algebra.hospital.domain.Doctor;
import hr.algebra.hospital.domain.Patient;
import hr.algebra.hospital.repository.AppointmentRepository;
import hr.algebra.hospital.repository.DoctorRepository;
import hr.algebra.hospital.repository.PatientRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WithMockUser(username = "receptionist", roles = "RECEPTIONIST")
class PatientDetailTest extends IntegrationTestBase {

    @Autowired
    PatientRepository patients;
    @Autowired
    DoctorRepository doctors;
    @Autowired
    AppointmentRepository appointments;

    @Test
    @DisplayName("the detail page shows every stored field")
    void detailShowsEveryField() throws Exception {
        Patient p = patients.search("Marić", false, PageRequest.of(0, 1)).getContent().getFirst();

        mvc.perform(get("/patients/" + p.getId()))
           .andExpect(status().isOk())
           .andExpect(view().name("patients/detail"))
           .andExpect(content().string(containsString("Marko Marić")))
           .andExpect(content().string(containsString("marko.maric@example.com")))
           .andExpect(content().string(containsString("+385 91 111 2233")))
           .andExpect(content().string(containsString("Ilica 112")))
           .andExpect(content().string(containsString("Zagreb")))
           .andExpect(content().string(containsString("10000")));
    }

    @Test
    @DisplayName("the detail page lists the patient's appointments, most recent first")
    void appointmentsAreMostRecentFirst() throws Exception {
        Patient p = new Patient();
        p.setFirstName("Dvije");
        p.setLastName("Termina");
        p.setDateOfBirth(LocalDate.of(1988, 2, 2));
        patients.save(p);

        Doctor doctor = doctors.findAll().getFirst();
        appointments.save(appointment(p, doctor, LocalDateTime.now().plusDays(30).withNano(0), "Older visit"));
        appointments.save(appointment(p, doctor, LocalDateTime.now().plusDays(60).withNano(0), "Newer visit"));

        String html = mvc.perform(get("/patients/" + p.getId()))
                         .andExpect(status().isOk())
                         .andExpect(content().string(containsString("Older visit")))
                         .andExpect(content().string(containsString("Newer visit")))
                         .andReturn().getResponse().getContentAsString();

        assertThat(html.indexOf("Newer visit")).isLessThan(html.indexOf("Older visit"));
    }

    @Test
    @DisplayName("a patient with no appointments says so")
    void noAppointments() throws Exception {
        Patient p = new Patient();
        p.setFirstName("Bez");
        p.setLastName("Termina");
        p.setDateOfBirth(LocalDate.of(1995, 6, 6));
        patients.save(p);

        mvc.perform(get("/patients/" + p.getId()))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("No appointments for this patient")));
    }

    @Test
    @DisplayName("an unknown patient id gives a not found response")
    void unknownPatient() throws Exception {
        mvc.perform(get("/patients/999999"))
           .andExpect(status().isNotFound());
    }

    private Appointment appointment(Patient patient, Doctor doctor, LocalDateTime at, String reason) {
        Appointment a = new Appointment();
        a.setPatient(patient);
        a.setDoctor(doctor);
        a.setScheduledAt(at);
        a.setReason(reason);
        return a;
    }
}
