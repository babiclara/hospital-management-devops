package hr.algebra.hospital.web;

import hr.algebra.hospital.domain.Doctor;
import hr.algebra.hospital.service.AppointmentService;
import hr.algebra.hospital.service.DoctorService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/doctors")
public class DoctorController {

    private final DoctorService doctors;
    private final AppointmentService appointments;

    public DoctorController(DoctorService doctors, AppointmentService appointments) {
        this.doctors = doctors;
        this.appointments = appointments;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String specialization, Model model) {
        boolean filtered = specialization != null && !specialization.isBlank();
        model.addAttribute("doctors",
                filtered ? doctors.findBySpecialization(specialization) : doctors.findAll());
        model.addAttribute("specialization", filtered ? specialization : "");
        model.addAttribute("specializations", doctors.findSpecializations());
        model.addAttribute("filtered", filtered);
        return "doctors/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("doctor", doctors.get(id));
        model.addAttribute("appointments", appointments.findForDoctor(id));
        return "doctors/detail";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("doctor", new Doctor());
        return "doctors/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("doctor") Doctor doctor,
                         BindingResult errors,
                         RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return "doctors/form";
        }
        Doctor saved = doctors.save(doctor);
        flash.addFlashAttribute("flash", "Dr " + saved.getFullName() + " was added.");
        return "redirect:/doctors";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("doctor", doctors.get(id));
        return "doctors/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id,
                         @Valid @ModelAttribute("doctor") Doctor doctor,
                         BindingResult errors,
                         RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return "doctors/form";
        }
        Doctor existing = doctors.get(id);
        doctor.setId(existing.getId());
        doctor.setActive(existing.isActive());
        doctor.setUser(existing.getUser());
        doctor.setCreatedAt(existing.getCreatedAt());

        Doctor saved = doctors.save(doctor);
        flash.addFlashAttribute("flash", "Dr " + saved.getFullName() + " was updated.");
        return "redirect:/doctors";
    }

    @PostMapping("/{id}/active")
    public String setActive(@PathVariable Long id,
                            @RequestParam boolean active,
                            RedirectAttributes flash) {
        Doctor changed = doctors.setActive(id, active);
        flash.addFlashAttribute("flash", "Dr " + changed.getFullName()
                + (active ? " is available again." : " was deactivated."));
        return "redirect:/doctors";
    }
}
