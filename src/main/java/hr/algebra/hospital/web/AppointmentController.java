package hr.algebra.hospital.web;

import hr.algebra.hospital.domain.Appointment;
import hr.algebra.hospital.domain.AppointmentStatus;
import hr.algebra.hospital.domain.Doctor;
import hr.algebra.hospital.service.AppointmentService;
import hr.algebra.hospital.service.DoctorService;
import hr.algebra.hospital.service.PatientService;
import hr.algebra.hospital.service.SchedulingConflictException;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Optional;

@Controller
@RequestMapping("/appointments")
public class AppointmentController {

    private final AppointmentService appointments;
    private final PatientService patients;
    private final DoctorService doctors;

    public AppointmentController(AppointmentService appointments,
                                 PatientService patients,
                                 DoctorService doctors) {
        this.appointments = appointments;
        this.patients = patients;
        this.doctors = doctors;
    }

    @GetMapping
    public String list(Authentication authentication, Model model) {
        Optional<Doctor> signedIn = doctors.findByUsername(authentication.getName());
        model.addAttribute("appointments",
                signedIn.map(doctor -> appointments.findForDoctor(doctor.getId()))
                        .orElseGet(appointments::findAll));
        model.addAttribute("ownList", signedIn.isPresent());
        return "appointments/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new AppointmentForm());
        addChoices(model);
        return "appointments/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") AppointmentForm form,
                         BindingResult errors,
                         Model model,
                         RedirectAttributes flash) {
        if (errors.hasErrors()) {
            addChoices(model);
            return "appointments/form";
        }

        Appointment appointment = new Appointment();
        appointment.setPatient(patients.get(form.getPatientId()));
        appointment.setDoctor(doctors.get(form.getDoctorId()));
        appointment.setScheduledAt(form.getScheduledAt());
        appointment.setReason(form.getReason());

        try {
            Appointment saved = appointments.schedule(appointment);
            flash.addFlashAttribute("flash",
                    saved.getPatient().getFullName() + " is booked in with Dr "
                            + saved.getDoctor().getFullName() + ".");
            return "redirect:/appointments";
        } catch (SchedulingConflictException clash) {
            errors.reject("clash", clash.getMessage());
            addChoices(model);
            return "appointments/form";
        }
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Authentication authentication, Model model) {
        Appointment appointment = appointments.get(id);
        mustBeOwn(authentication, appointment);

        AppointmentForm form = new AppointmentForm();
        form.setPatientId(appointment.getPatient().getId());
        form.setDoctorId(appointment.getDoctor().getId());
        form.setScheduledAt(appointment.getScheduledAt());
        form.setReason(appointment.getReason());

        model.addAttribute("form", form);
        model.addAttribute("appointmentId", id);
        addChoices(model);
        return "appointments/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id,
                         @Valid @ModelAttribute("form") AppointmentForm form,
                         BindingResult errors,
                         Authentication authentication,
                         Model model,
                         RedirectAttributes flash) {
        mustBeOwn(authentication, appointments.get(id));

        if (errors.hasErrors()) {
            model.addAttribute("appointmentId", id);
            addChoices(model);
            return "appointments/form";
        }

        Appointment appointment = appointments.get(id);
        appointment.setPatient(patients.get(form.getPatientId()));
        appointment.setDoctor(doctors.get(form.getDoctorId()));
        appointment.setScheduledAt(form.getScheduledAt());
        appointment.setReason(form.getReason());

        try {
            appointments.update(appointment);
            flash.addFlashAttribute("flash", "The appointment was updated.");
            return "redirect:/appointments";
        } catch (SchedulingConflictException clash) {
            errors.reject("clash", clash.getMessage());
            model.addAttribute("appointmentId", id);
            addChoices(model);
            return "appointments/form";
        }
    }

    @PostMapping("/{id}/status")
    public String changeStatus(@PathVariable Long id,
                               @RequestParam AppointmentStatus status,
                               Authentication authentication,
                               RedirectAttributes flash) {
        mustBeOwn(authentication, appointments.get(id));

        Appointment changed = appointments.changeStatus(id, status);
        flash.addFlashAttribute("flash",
                "The appointment for " + changed.getPatient().getFullName() + " is now "
                        + status.name().toLowerCase() + ".");
        return "redirect:/appointments";
    }

    // A doctor only gets at their own appointments. An administrator or a
    // receptionist has no doctor record, so the rule does not apply to them.
    private void mustBeOwn(Authentication authentication, Appointment appointment) {
        doctors.findByUsername(authentication.getName()).ifPresent(signedIn -> {
            if (!signedIn.getId().equals(appointment.getDoctor().getId())) {
                throw new AccessDeniedException("That appointment belongs to another doctor");
            }
        });
    }

    private void addChoices(Model model) {
        model.addAttribute("patients",
                patients.search("", false, PageRequest.of(0, 500)).getContent());
        model.addAttribute("doctors", doctors.findAvailable());
    }
}
