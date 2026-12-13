package hr.algebra.hospital.service;

import hr.algebra.hospital.domain.AppUser;
import hr.algebra.hospital.domain.Role;
import hr.algebra.hospital.repository.AppUserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class AppUserService {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public AppUserService(AppUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public List<AppUser> findAll() {
        return users.findAll(Sort.by("username"));
    }

    @Transactional(readOnly = true)
    public AppUser get(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User", id));
    }

    @Transactional(readOnly = true)
    public boolean usernameTaken(String username) {
        return users.existsByUsername(username);
    }

    public AppUser create(String username, String fullName, Role role, String password) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setFullName(fullName);
        user.setRole(role);
        // NFR-04: only the hash is ever stored.
        user.setPasswordHash(encoder.encode(password));
        return users.save(user);
    }

    public AppUser rename(Long id, String fullName, Role role) {
        AppUser user = get(id);
        user.setFullName(fullName);
        user.setRole(role);
        return users.save(user);
    }

    public AppUser resetPassword(Long id, String password) {
        AppUser user = get(id);
        user.setPasswordHash(encoder.encode(password));
        return users.save(user);
    }

    public AppUser setActive(Long id, boolean active) {
        AppUser user = get(id);
        user.setActive(active);
        return users.save(user);
    }
}
