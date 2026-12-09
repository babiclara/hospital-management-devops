package hr.algebra.hospital.repository;

import hr.algebra.hospital.domain.Doctor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {
    List<Doctor> findByActiveTrueOrderByLastNameAsc();

    List<Doctor> findAllByOrderByLastNameAsc();

    List<Doctor> findBySpecializationIgnoreCaseAndActiveTrueOrderByLastNameAsc(String specialization);

    Optional<Doctor> findByUserUsername(String username);

    @Query("SELECT DISTINCT d.specialization FROM Doctor d WHERE d.active = TRUE ORDER BY d.specialization")
    List<String> findSpecializations();
}
