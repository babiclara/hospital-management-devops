package hr.algebra.hospital.web;

import hr.algebra.hospital.domain.AppUser;
import hr.algebra.hospital.domain.Role;
import hr.algebra.hospital.service.AppUserService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/users")
public class UserController {

    private static final int SHORTEST_PASSWORD = 8;

    private final AppUserService users;

    public UserController(AppUserService users) {
        this.users = users;
    }

    @ModelAttribute("roles")
    public Role[] roles() {
        return Role.values();
    }

    @GetMapping
    public String list(Authentication authentication, Model model) {
        model.addAttribute("users", users.findAll());
        model.addAttribute("me", authentication.getName());
        return "users/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("user", new UserForm());
        return "users/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("user") UserForm form,
                         BindingResult errors,
                         RedirectAttributes flash) {
        if (form.getUsername() != null && users.usernameTaken(form.getUsername())) {
            errors.rejectValue("username", "taken", "That username is already in use");
        }
        if (form.getPassword() == null || form.getPassword().isBlank()) {
            errors.rejectValue("password", "required", "A password is required");
        } else if (form.getPassword().length() < SHORTEST_PASSWORD) {
            errors.rejectValue("password", "short", "Use at least 8 characters");
        }
        if (errors.hasErrors()) {
            return "users/form";
        }

        AppUser saved = users.create(form.getUsername(), form.getFullName(),
                form.getRole(), form.getPassword());
        flash.addFlashAttribute("flash", saved.getUsername() + " can now sign in.");
        return "redirect:/users";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        AppUser user = users.get(id);

        UserForm form = new UserForm();
        form.setId(user.getId());
        form.setUsername(user.getUsername());
        form.setFullName(user.getFullName());
        form.setRole(user.getRole());

        model.addAttribute("user", form);
        return "users/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id,
                         @Valid @ModelAttribute("user") UserForm form,
                         BindingResult errors,
                         Authentication authentication,
                         RedirectAttributes flash) {
        AppUser existing = users.get(id);

        if (isMe(authentication, existing) && form.getRole() != existing.getRole()) {
            errors.rejectValue("role", "self", "You cannot change your own role");
        }
        boolean changingPassword = form.getPassword() != null && !form.getPassword().isBlank();
        if (changingPassword && form.getPassword().length() < SHORTEST_PASSWORD) {
            errors.rejectValue("password", "short", "Use at least 8 characters");
        }
        if (errors.hasErrors()) {
            form.setId(id);
            form.setUsername(existing.getUsername());
            return "users/form";
        }

        users.rename(id, form.getFullName(), form.getRole());
        if (changingPassword) {
            users.resetPassword(id, form.getPassword());
        }

        flash.addFlashAttribute("flash", existing.getUsername() + " was updated"
                + (changingPassword ? ", with a new password." : "."));
        return "redirect:/users";
    }

    @PostMapping("/{id}/active")
    public String setActive(@PathVariable Long id,
                            @RequestParam boolean active,
                            Authentication authentication,
                            RedirectAttributes flash) {
        AppUser user = users.get(id);

        // Otherwise an administrator can lock themselves out of their own system.
        if (isMe(authentication, user) && !active) {
            flash.addFlashAttribute("problem", "You cannot deactivate the account you are signed in with.");
            return "redirect:/users";
        }

        users.setActive(id, active);
        flash.addFlashAttribute("flash", user.getUsername()
                + (active ? " can sign in again." : " can no longer sign in."));
        return "redirect:/users";
    }

    private boolean isMe(Authentication authentication, AppUser user) {
        return user.getUsername().equals(authentication.getName());
    }
}
