package hr.algebra.hospital.unit;

import hr.algebra.hospital.domain.*;
import hr.algebra.hospital.repository.MedicalRecordRepository;
import hr.algebra.hospital.service.MedicalRecordService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CsvExportTest {

    private final MedicalRecordRepository repository = mock(MedicalRecordRepository.class);
    private final MedicalRecordService service = new MedicalRecordService(repository);

    @Test
    @DisplayName("the export starts with a header row")
    void headerRow() {
        when(repository.findByDoctorIdOrderByVisitDateDesc(1L)).thenReturn(List.of());

        assertThat(service.exportCsv(1L))
                .isEqualTo("visit_date,patient,date_of_birth,diagnosis,notes\n");
    }

    @Test
    @DisplayName("a comma inside a field does not break the columns")
    void commaIsQuoted() {
        when(repository.findByDoctorIdOrderByVisitDateDesc(1L))
                .thenReturn(List.of(record("Flu, mild", "Rest, fluids")));

        String csv = service.exportCsv(1L);

        assertThat(csv).contains("\"Flu, mild\"").contains("\"Rest, fluids\"");
        assertThat(csv.lines().count()).isEqualTo(2);
    }

    @Test
    @DisplayName("a quote inside a field is doubled")
    void quoteIsDoubled() {
        when(repository.findByDoctorIdOrderByVisitDateDesc(1L))
                .thenReturn(List.of(record("Said \"it hurts\"", null)));

        assertThat(service.exportCsv(1L)).contains("\"Said \"\"it hurts\"\"\"");
    }

    @Test
    @DisplayName("a newline inside the notes stays inside its own field")
    void newlineStaysQuoted() {
        when(repository.findByDoctorIdOrderByVisitDateDesc(1L))
                .thenReturn(List.of(record("Checked", "First line\nSecond line")));

        String csv = service.exportCsv(1L);

        assertThat(csv).contains("\"First line\nSecond line\"");
        assertThat(csv).endsWith("\n");
    }

    @Test
    @DisplayName("missing notes come out as an empty field, not as null")
    void missingNotes() {
        when(repository.findByDoctorIdOrderByVisitDateDesc(1L))
                .thenReturn(List.of(record("Checked", null)));

        assertThat(service.exportCsv(1L)).doesNotContain("null").endsWith(",\"\"\n");
    }

    private MedicalRecord record(String diagnosis, String notes) {
        Patient patient = new Patient();
        patient.setFirstName("Marko");
        patient.setLastName("Marić");
        patient.setDateOfBirth(LocalDate.of(1985, 3, 14));

        MedicalRecord record = new MedicalRecord();
        record.setPatient(patient);
        record.setVisitDate(LocalDate.of(2026, 12, 1));
        record.setDiagnosis(diagnosis);
        record.setNotes(notes);
        return record;
    }
}
