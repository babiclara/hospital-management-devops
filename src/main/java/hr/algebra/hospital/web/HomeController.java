package hr.algebra.hospital.web;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    @GetMapping("/")
    public String home(Authentication authentication, Model model) {
        model.addAttribute("username", authentication.getName());
        model.addAttribute("role", roleLabel(authentication));
        return "home";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    // Spring Security hands back every authority it granted, password factor included,
    // so the role has to be picked out of the list before it can be shown.
    private String roleLabel(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .map(HomeController::describe)
                .findFirst()
                .orElse("Unknown");
    }

    private static String describe(String name) {
        return switch (name) {
            case "ADMIN" -> "Administrator";
            case "DOCTOR" -> "Doctor";
            case "RECEPTIONIST" -> "Receptionist";
            default -> name;
        };
    }
}
