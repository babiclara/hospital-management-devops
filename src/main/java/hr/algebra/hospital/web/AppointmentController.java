package hr.algebra.hospital.web;

import hr.algebra.hospital.domain.Appointment;
import hr.algebra.hospital.service.AppointmentService;
import hr.algebra.hospital.service.DoctorService;
import hr.algebra.hospital.service.PatientService;
import hr.algebra.hospital.service.SchedulingConflictException;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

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
    public String list(Model model) {
        model.addAttribute("appointments", appointments.findAll());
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

    private void addChoices(Model model) {
        model.addAttribute("patients",
                patients.search("", false, PageRequest.of(0, 500)).getContent());
        model.addAttribute("doctors", doctors.findAvailable());
    }
}
