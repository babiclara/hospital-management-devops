package hr.algebra.hospital.unit;

import hr.algebra.hospital.domain.Patient;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class PatientValidationTest {

    static Validator validator;

    @BeforeAll
    static void setUp() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            validator = factory.getValidator();
        }
    }

    private static Patient valid() {
        Patient p = new Patient();
        p.setFirstName("Marko");
        p.setLastName("Marić");
        p.setDateOfBirth(LocalDate.of(1985, 3, 14));
        p.setEmail("marko.maric@example.com");
        p.setPhone("+385 91 111 2233");
        return p;
    }

    private static Set<String> violatedFields(Patient p) {
        return validator.validate(p).stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    @Test
    @DisplayName("a complete patient passes validation")
    void completePatientIsValid() {
        assertThat(violatedFields(valid())).isEmpty();
    }

    @Test
    @DisplayName("first name is required")
    void firstNameRequired() {
        Patient p = valid();
        p.setFirstName("  ");
        assertThat(violatedFields(p)).contains("firstName");
    }

    @Test
    @DisplayName("last name is required")
    void lastNameRequired() {
        Patient p = valid();
        p.setLastName(null);
        assertThat(violatedFields(p)).contains("lastName");
    }

    @Test
    @DisplayName("date of birth is required")
    void dateOfBirthRequired() {
        Patient p = valid();
        p.setDateOfBirth(null);
        assertThat(violatedFields(p)).contains("dateOfBirth");
    }

    @Test
    @DisplayName("a date of birth in the future is rejected")
    void dateOfBirthMustBeInThePast() {
        Patient p = valid();
        p.setDateOfBirth(LocalDate.now().plusDays(1));
        assertThat(violatedFields(p)).contains("dateOfBirth");
    }

    @Test
    @DisplayName("a malformed e-mail address is rejected")
    void emailMustLookLikeAnEmail() {
        Patient p = valid();
        p.setEmail("not-an-email");
        assertThat(violatedFields(p)).contains("email");
    }

    @Test
    @DisplayName("e-mail and phone are optional")
    void contactDetailsAreOptional() {
        Patient p = valid();
        p.setEmail(null);
        p.setPhone(null);
        assertThat(violatedFields(p)).isEmpty();
    }
}
