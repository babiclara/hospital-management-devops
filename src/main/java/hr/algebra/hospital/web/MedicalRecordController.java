package hr.algebra.hospital.web;

import hr.algebra.hospital.domain.Appointment;
import hr.algebra.hospital.domain.Doctor;
import hr.algebra.hospital.domain.MedicalRecord;
import hr.algebra.hospital.service.AppointmentService;
import hr.algebra.hospital.service.DoctorService;
import hr.algebra.hospital.service.MedicalRecordService;
import hr.algebra.hospital.service.NotFoundException;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Controller
@RequestMapping("/records")
public class MedicalRecordController {

    private final MedicalRecordService records;
    private final AppointmentService appointments;
    private final DoctorService doctors;

    public MedicalRecordController(MedicalRecordService records,
                                   AppointmentService appointments,
                                   DoctorService doctors) {
        this.records = records;
        this.appointments = appointments;
        this.doctors = doctors;
    }

    @GetMapping
    public String list(Authentication authentication, Model model) {
        Doctor signedIn = doctors.findByUsername(authentication.getName()).orElse(null);
        model.addAttribute("records",
                signedIn == null ? records.findAll() : records.findForDoctor(signedIn.getId()));
        model.addAttribute("ownRecords", signedIn != null);
        return "records/list";
    }

    @GetMapping("/new")
    public String newForm(@RequestParam(required = false) Long appointmentId,
                          Authentication authentication,
                          Model model) {
        MedicalRecordForm form = new MedicalRecordForm();
        if (appointmentId != null) {
            Appointment appointment = appointments.get(appointmentId);
            form.setAppointmentId(appointmentId);
            form.setVisitDate(appointment.getScheduledAt().toLocalDate());
        }
        model.addAttribute("form", form);
        model.addAttribute("appointments", writableAppointments(authentication));
        return "records/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") MedicalRecordForm form,
                         BindingResult errors,
                         Authentication authentication,
                         Model model,
                         RedirectAttributes flash) {
        if (!errors.hasErrors() && records.findForAppointment(form.getAppointmentId()).isPresent()) {
            errors.reject("duplicate", "That appointment already has a record.");
        }
        if (errors.hasErrors()) {
            model.addAttribute("appointments", writableAppointments(authentication));
            return "records/form";
        }

        Appointment appointment = appointments.get(form.getAppointmentId());
        MedicalRecord record = new MedicalRecord();
        record.setAppointment(appointment);
        record.setPatient(appointment.getPatient());
        record.setDoctor(appointment.getDoctor());
        record.setVisitDate(form.getVisitDate());
        record.setDiagnosis(form.getDiagnosis());
        record.setNotes(form.getNotes());

        records.save(record);
        flash.addFlashAttribute("flash",
                "The visit for " + appointment.getPatient().getFullName() + " was written up.");
        return "redirect:/records";
    }

    @GetMapping("/export")
    @ResponseBody
    public ResponseEntity<byte[]> export(Authentication authentication) {
        Doctor signedIn = doctors.findByUsername(authentication.getName())
                .orElseThrow(() -> new NotFoundException("No doctor profile is linked to " + authentication.getName()));

        byte[] csv = records.exportCsv(signedIn.getId()).getBytes(StandardCharsets.UTF_8);
        String filename = "records-" + signedIn.getLastName().toLowerCase() + ".csv";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv);
    }

    // Only the visits that still need writing up. Offering one that already has
    // a record just produces an error the form could have avoided.
    private List<Appointment> writableAppointments(Authentication authentication) {
        return doctors.findByUsername(authentication.getName())
                .map(doctor -> appointments.findForDoctor(doctor.getId()))
                .orElseGet(appointments::findAll)
                .stream()
                .filter(a -> records.findForAppointment(a.getId()).isEmpty())
                .toList();
    }
}
