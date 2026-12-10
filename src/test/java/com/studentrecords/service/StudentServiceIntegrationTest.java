package com.studentrecords.service;

import com.studentrecords.dto.StudentFilter;
import com.studentrecords.dto.StudentForm;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.exception.DuplicateEmailException;
import com.studentrecords.exception.DuplicateRegistrationNumberException;
import com.studentrecords.exception.StudentNotFoundException;
import com.studentrecords.model.Program;
import com.studentrecords.model.Student;
import com.studentrecords.model.StudentStatus;
import com.studentrecords.support.AbstractPostgresTest;
import com.studentrecords.support.TestFixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StudentServiceIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private StudentService studentService;

    @Test
    @DisplayName("creates a student and reads it back with joined program and department")
    void createsAndRetrievesStudent() {
        Program program = anyProgram();
        StudentForm form = TestFixtures.form("SR-T-0001", "avery.nakamura@students.example.edu",
                program.getDepartmentId(), program.getId());

        long id = studentService.create(form);
        Student stored = studentService.requireStudent(id);

        assertThat(stored.getRegistrationNumber()).isEqualTo("SR-T-0001");
        assertThat(stored.getFullName()).isEqualTo("Avery Nakamura");
        assertThat(stored.getProgramName()).isEqualTo(program.getProgramName());
        assertThat(stored.getDepartmentName()).isEqualTo(departmentOf(program).getDepartmentName());
        assertThat(stored.getStatus()).isEqualTo(StudentStatus.ACTIVE);
        assertThat(stored.getCreatedAt()).isNotNull();
        assertThat(stored.getUpdatedAt()).isNotNull();
        assertThat(studentDao.findByRegistrationNumber("SR-T-0001")).isPresent();
    }

    @Test
    @DisplayName("rejects a duplicate registration number")
    void rejectsDuplicateRegistrationNumber() {
        Program program = anyProgram();
        studentService.create(TestFixtures.form("SR-T-0002", "first@students.example.edu",
                program.getDepartmentId(), program.getId()));

        StudentForm duplicate = TestFixtures.form("SR-T-0002", "second@students.example.edu",
                program.getDepartmentId(), program.getId());

        assertThatThrownBy(() -> studentService.create(duplicate))
                .isInstanceOf(DuplicateRegistrationNumberException.class)
                .hasMessageContaining("already assigned");
        assertThat(studentDao.countAll()).isEqualTo(1);
    }

    @Test
    @DisplayName("rejects a duplicate email address regardless of letter case")
    void rejectsDuplicateEmailCaseInsensitively() {
        Program program = anyProgram();
        studentService.create(TestFixtures.form("SR-T-0003", "Case.Sensitive@students.example.edu",
                program.getDepartmentId(), program.getId()));

        StudentForm duplicate = TestFixtures.form("SR-T-0004", "case.sensitive@students.example.edu",
                program.getDepartmentId(), program.getId());

        assertThatThrownBy(() -> studentService.create(duplicate))
                .isInstanceOf(DuplicateEmailException.class);
        assertThat(studentDao.countAll()).isEqualTo(1);
    }

    @Test
    @DisplayName("updates a record, refreshes updated_at and allows keeping its own email")
    void updatesStudent() {
        Program program = anyProgram();
        long id = studentService.create(TestFixtures.form("SR-T-0005", "update.me@students.example.edu",
                program.getDepartmentId(), program.getId()));
        Student before = studentService.requireStudent(id);
        LocalDateTime beforeStamp = LocalDateTime.ofInstant(before.getUpdatedAt(), ZoneOffset.UTC);

        StudentForm edit = TestFixtures.form("SR-T-0005", "update.me@students.example.edu",
                program.getDepartmentId(), program.getId());
        edit.setLastName("Updated");
        edit.setSemester(6);
        edit.setStatus(StudentStatus.GRADUATED.name());
        studentService.update(id, edit);

        Student after = studentService.requireStudent(id);
        assertThat(after.getLastName()).isEqualTo("Updated");
        assertThat(after.getSemester()).isEqualTo(6);
        assertThat(after.getStatus()).isEqualTo(StudentStatus.GRADUATED);
        assertThat(LocalDateTime.ofInstant(after.getUpdatedAt(), ZoneOffset.UTC)).isAfterOrEqualTo(beforeStamp);
    }

    @Test
    @DisplayName("editing with blank optional address fields keeps stored values")
    void editingKeepsOptionalFieldsWhenBlank() {
        Program program = anyProgram();
        long id = studentService.create(TestFixtures.form("SR-T-0006", "keep.fields@students.example.edu",
                program.getDepartmentId(), program.getId()));

        StudentForm edit = TestFixtures.form("SR-T-0006", "keep.fields@students.example.edu",
                program.getDepartmentId(), program.getId());
        edit.setAddressLine1("");
        edit.setCity(null);
        edit.setState("");
        edit.setPostalCode("   ");
        studentService.update(id, edit);

        Student after = studentService.requireStudent(id);
        assertThat(after.getAddressLine1()).isEqualTo("12 Campus Road");
        assertThat(after.getCity()).isEqualTo("Springfield");
        assertThat(after.getState()).isEqualTo("Northshire");
        assertThat(after.getPostalCode()).isEqualTo("48123");
    }

    @Test
    @DisplayName("deletes a student and reports missing records")
    void deletesStudent() {
        Program program = anyProgram();
        long id = studentService.create(TestFixtures.form("SR-T-0007", "delete.me@students.example.edu",
                program.getDepartmentId(), program.getId()));

        studentService.delete(id);

        assertThat(studentDao.findById(id)).isEmpty();
        assertThatThrownBy(() -> studentService.requireStudent(id)).isInstanceOf(StudentNotFoundException.class);
        assertThatThrownBy(() -> studentService.delete(id)).isInstanceOf(StudentNotFoundException.class);
    }

    @Test
    @DisplayName("rejects an unknown degree")
    void rejectsUnknownDegree() {
        Program program = anyProgram();
        StudentForm form = TestFixtures.form("SR-T-0008", "mismatch@students.example.edu",
                -1L, program.getId());

        assertThatThrownBy(() -> studentService.create(form))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("degree does not exist");
        assertThat(studentDao.countAll()).isZero();
    }

    @Test
    @DisplayName("rejects an academic year that does not span consecutive years")
    void rejectsInvalidAcademicYear() {
        Program program = anyProgram();
        StudentForm form = TestFixtures.form("SR-T-0009", "year@students.example.edu",
                program.getDepartmentId(), program.getId());
        form.setAcademicYear("2020-2029");

        assertThatThrownBy(() -> studentService.create(form))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("consecutive years");
    }

    @Test
    @DisplayName("rejects an admission date too close to the date of birth")
    void rejectsImpossibleDates() {
        Program program = anyProgram();
        StudentForm form = TestFixtures.form("SR-T-0010", "dates@students.example.edu",
                program.getDepartmentId(), program.getId());
        form.setDateOfBirth(LocalDate.now().minusYears(10));
        form.setAdmissionDate(LocalDate.now().minusYears(9));

        assertThatThrownBy(() -> studentService.create(form))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("at least 15 years");
    }

    @Test
    @DisplayName("failed writes roll back: no partial row is left behind")
    void failedWriteRollsBack() {
        Program program = anyProgram();
        studentService.create(TestFixtures.form("SR-T-0011", "rollback@students.example.edu",
                program.getDepartmentId(), program.getId()));

        StudentForm duplicate = TestFixtures.form("SR-T-0011", "other.email@students.example.edu",
                program.getDepartmentId(), program.getId());

        assertThatThrownBy(() -> studentService.create(duplicate)).isInstanceOf(DuplicateRegistrationNumberException.class);
        assertThat(studentDao.countAll()).isEqualTo(1);
        assertThat(studentDao.findByEmail("other.email@students.example.edu")).isEmpty();
    }

    @Test
    @DisplayName("search normalises filters and paginates")
    void searchUsesServerSidePagination() {
        Program program = anyProgram();
        for (int i = 0; i < 25; i++) {
            studentDao.insert(TestFixtures.student("SR-P-%04d".formatted(i),
                    "page%d@students.example.edu".formatted(i), program.getId()));
        }

        StudentFilter filter = new StudentFilter();
        filter.setPage(2);
        filter.setSize(10);
        filter.setSort("registrationNumber");
        filter.setDirection("asc");

        var page = studentService.search(filter);
        assertThat(page.totalElements()).isEqualTo(25);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.items()).hasSize(10);
        assertThat(page.items().get(0).getRegistrationNumber()).isEqualTo("SR-P-0010");
    }
}
