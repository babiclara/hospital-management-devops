package hr.algebra.hospital.integration;

import hr.algebra.hospital.domain.AppUser;
import hr.algebra.hospital.domain.Role;
import hr.algebra.hospital.repository.AppUserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UserAccountTest extends IntegrationTestBase {

    @Autowired
    AppUserRepository users;
    @Autowired
    PasswordEncoder encoder;

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("the list shows every account with its role")
    void listShowsEveryAccount() throws Exception {
        mvc.perform(get("/users"))
           .andExpect(status().isOk())
           .andExpect(view().name("users/list"))
           .andExpect(content().string(containsString("receptionist")))
           .andExpect(content().string(containsString("dr.horvat")))
           .andExpect(content().string(containsString("Admin")));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("a new account is created with a hashed password and can sign in")
    void newAccountCanSignIn() throws Exception {
        mvc.perform(post("/users").with(csrf())
                   .param("username", "nova.sestra")
                   .param("fullName", "Nova Sestra")
                   .param("role", "RECEPTIONIST")
                   .param("password", "pocetna123"))
           .andExpect(status().is3xxRedirection())
           .andExpect(redirectedUrl("/users"));

        AppUser created = users.findByUsername("nova.sestra").orElseThrow();
        assertThat(created.getRole()).isEqualTo(Role.RECEPTIONIST);
        // NFR-04: never the plain text.
        assertThat(created.getPasswordHash()).startsWith("$2");
        assertThat(created.getPasswordHash()).isNotEqualTo("pocetna123");
        assertThat(encoder.matches("pocetna123", created.getPasswordHash())).isTrue();

        mvc.perform(formLogin("/login").user("nova.sestra").password("pocetna123"))
           .andExpect(redirectedUrl("/"));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("a duplicate username and a short password are both refused")
    void badInputIsRefused() throws Exception {
        long before = users.count();

        mvc.perform(post("/users").with(csrf())
                   .param("username", "admin")
                   .param("fullName", "Drugi Admin")
                   .param("role", "ADMIN")
                   .param("password", "dovoljnodugo"))
           .andExpect(status().isOk())
           .andExpect(model().attributeHasFieldErrors("user", "username"));

        mvc.perform(post("/users").with(csrf())
                   .param("username", "kratka.lozinka")
                   .param("fullName", "Kratka Lozinka")
                   .param("role", "DOCTOR")
                   .param("password", "kratka"))
           .andExpect(status().isOk())
           .andExpect(model().attributeHasFieldErrors("user", "password"));

        assertThat(users.count()).isEqualTo(before);
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("disabling an account stops that person signing in, and enabling lets them back")
    void disablingStopsSignIn() throws Exception {
        AppUser user = newUser("privremeni", "lozinka12345");

        mvc.perform(formLogin("/login").user("privremeni").password("lozinka12345"))
           .andExpect(redirectedUrl("/"));

        mvc.perform(post("/users/" + user.getId() + "/active").with(csrf())
                   .param("active", "false"))
           .andExpect(status().is3xxRedirection());

        // The record is still there, the person just cannot get in.
        assertThat(users.findById(user.getId())).isPresent();
        mvc.perform(formLogin("/login").user("privremeni").password("lozinka12345"))
           .andExpect(redirectedUrl("/login?error"));

        mvc.perform(post("/users/" + user.getId() + "/active").with(csrf())
                   .param("active", "true"))
           .andExpect(status().is3xxRedirection());

        mvc.perform(formLogin("/login").user("privremeni").password("lozinka12345"))
           .andExpect(redirectedUrl("/"));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("an administrator cannot lock themselves out")
    void cannotDisableYourself() throws Exception {
        AppUser me = users.findByUsername("admin").orElseThrow();

        mvc.perform(post("/users/" + me.getId() + "/active").with(csrf())
                   .param("active", "false"))
           .andExpect(status().is3xxRedirection())
           .andExpect(flash().attributeExists("problem"));

        assertThat(users.findByUsername("admin").orElseThrow().isActive()).isTrue();
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("an administrator cannot change their own role")
    void cannotDemoteYourself() throws Exception {
        AppUser me = users.findByUsername("admin").orElseThrow();

        mvc.perform(post("/users/" + me.getId()).with(csrf())
                   .param("username", "admin")
                   .param("fullName", me.getFullName())
                   .param("role", "RECEPTIONIST"))
           .andExpect(status().isOk())
           .andExpect(model().attributeHasFieldErrors("user", "role"));

        assertThat(users.findByUsername("admin").orElseThrow().getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("editing without a password keeps the old one")
    void blankPasswordKeepsTheOldOne() throws Exception {
        AppUser user = newUser("ostaje", "staralozinka");
        String hashBefore = user.getPasswordHash();

        mvc.perform(post("/users/" + user.getId()).with(csrf())
                   .param("username", "ostaje")
                   .param("fullName", "Promijenjeno Ime")
                   .param("role", "DOCTOR")
                   .param("password", ""))
           .andExpect(status().is3xxRedirection());

        AppUser reloaded = users.findById(user.getId()).orElseThrow();
        assertThat(reloaded.getFullName()).isEqualTo("Promijenjeno Ime");
        assertThat(reloaded.getPasswordHash()).isEqualTo(hashBefore);
        mvc.perform(formLogin("/login").user("ostaje").password("staralozinka"))
           .andExpect(redirectedUrl("/"));
    }

    @Test
    @WithMockUser(username = "receptionist", roles = "RECEPTIONIST")
    @DisplayName("only an administrator reaches the accounts")
    void othersAreRefused() throws Exception {
        mvc.perform(get("/users")).andExpect(status().isForbidden());
        mvc.perform(get("/users/new")).andExpect(status().isForbidden());
        mvc.perform(post("/users").with(csrf())
                   .param("username", "nesmije")
                   .param("fullName", "Ne Smije")
                   .param("role", "ADMIN")
                   .param("password", "lozinka12345"))
           .andExpect(status().isForbidden());
    }

    private AppUser newUser(String username, String password) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setFullName("Test " + username);
        user.setRole(Role.DOCTOR);
        user.setPasswordHash(encoder.encode(password));
        return users.saveAndFlush(user);
    }
}
