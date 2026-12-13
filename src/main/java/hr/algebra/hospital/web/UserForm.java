package hr.algebra.hospital.web;

import hr.algebra.hospital.domain.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class UserForm {

    private Long id;

    @NotBlank(message = "A username is required")
    @Size(max = 60)
    @Pattern(regexp = "[a-z0-9._-]*", message = "Use lower case letters, digits, a dot, an underscore or a dash")
    private String username;

    @NotBlank(message = "A full name is required")
    @Size(max = 120)
    private String fullName;

    @NotNull(message = "Choose a role")
    private Role role;

    // Required when adding someone. Left blank on an edit it means "keep the
    // password they already have", so the length is checked in the controller
    // rather than here.
    private String password;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
