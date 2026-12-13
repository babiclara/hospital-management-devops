package hr.algebra.hospital.web;

import hr.algebra.hospital.domain.Patient;
import hr.algebra.hospital.service.AppointmentService;
import hr.algebra.hospital.service.MedicalRecordService;
import hr.algebra.hospital.service.PatientService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/patients")
public class PatientController {

    private final PatientService patients;
    private final AppointmentService appointments;
    private final MedicalRecordService records;

    public PatientController(PatientService patients,
                             AppointmentService appointments,
                             MedicalRecordService records) {
        this.patients = patients;
        this.appointments = appointments;
        this.records = records;
    }

    @GetMapping
    public String list(@RequestParam(name = "q", required = false) String term,
                       @RequestParam(name = "includeInactive", defaultValue = "false") boolean includeInactive,
                       Model model) {
        model.addAttribute("patients",
                patients.search(term, includeInactive, PageRequest.of(0, 100)).getContent());
        model.addAttribute("term", term == null ? "" : term);
        model.addAttribute("includeInactive", includeInactive);
        return "patients/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("patient", patients.get(id));
        model.addAttribute("appointments", appointments.findForPatient(id));
        model.addAttribute("records", records.findForPatient(id));
        return "patients/detail";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("patient", new Patient());
        return "patients/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("patient") Patient patient,
                         BindingResult errors,
                         RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return "patients/form";
        }
        Patient saved = patients.save(patient);
        flash.addFlashAttribute("flash", saved.getFullName() + " was registered.");
        return "redirect:/patients";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("patient", patients.get(id));
        return "patients/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id,
                         @Valid @ModelAttribute("patient") Patient patient,
                         BindingResult errors,
                         RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return "patients/form";
        }
        Patient existing = patients.get(id);
        patient.setId(existing.getId());
        patient.setActive(existing.isActive());
        patient.setCreatedAt(existing.getCreatedAt());
        Patient saved = patients.save(patient);
        flash.addFlashAttribute("flash", saved.getFullName() + " was updated.");
        return "redirect:/patients";
    }

    @PostMapping("/{id}/active")
    public String setActive(@PathVariable Long id,
                            @RequestParam boolean active,
                            RedirectAttributes flash) {
        Patient changed = patients.setActive(id, active);
        flash.addFlashAttribute("flash", changed.getFullName()
                + (active ? " is active again." : " was deactivated."));
        return "redirect:/patients";
    }

}
