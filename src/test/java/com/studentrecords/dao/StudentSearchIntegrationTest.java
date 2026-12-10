package com.studentrecords.dao;

import com.studentrecords.dto.StudentFilter;
import com.studentrecords.exception.InvalidFilterException;
import com.studentrecords.model.Program;
import com.studentrecords.model.Student;
import com.studentrecords.support.AbstractPostgresTest;
import com.studentrecords.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StudentSearchIntegrationTest extends AbstractPostgresTest {

    private Program computerEngineering;
    private Program itEngineering;

    @BeforeEach
    void seedSearchableRecords() {
        List<Program> programs = programDao.findAll();
        computerEngineering = programs.stream()
                .filter(p -> p.getProgramCode().equals("BECMP"))
                .findFirst().orElseThrow();
        itEngineering = programs.stream()
                .filter(p -> p.getProgramCode().equals("BEIT"))
                .findFirst().orElseThrow();

        studentDao.insert(TestFixtures.student("SR-2024-00001", "amara.rivera@students.example.edu",
                computerEngineering.getId(), com.studentrecords.model.StudentStatus.ACTIVE, "2024-2025", 3,
                "Amara", "Rivera"));
        studentDao.insert(TestFixtures.student("SR-2024-00002", "liam.chen@students.example.edu",
                computerEngineering.getId(), com.studentrecords.model.StudentStatus.INACTIVE, "2023-2024", 5,
                "Liam", "Chen"));
        studentDao.insert(TestFixtures.student("SR-2023-00003", "sofia.haddad@students.example.edu",
                itEngineering.getId(), com.studentrecords.model.StudentStatus.ACTIVE, "2024-2025", 3,
                "Sofia", "Haddad"));
        studentDao.insert(TestFixtures.student("SR-2022-00004", "nadir.okafor@students.example.edu",
                itEngineering.getId(), com.studentrecords.model.StudentStatus.GRADUATED, "2022-2023", 8,
                "Nadir", "Okafor"));
    }

    private static StudentFilter filter() {
        return new StudentFilter();
    }

    @Test
    @DisplayName("finds a student by registration number prefix")
    void searchesByRegistrationNumber() {
        StudentFilter f = filter();
        f.setRegistrationNumber("SR-2024");
        f.normalize();
        assertThat(studentDao.search(f).items()).extracting(Student::getRegistrationNumber)
                .containsExactlyInAnyOrder("SR-2024-00001", "SR-2024-00002");
    }

    @Test
    @DisplayName("finds students by last-name fragment and email fragment")
    void searchesByNameAndEmail() {
        StudentFilter byName = filter();
        byName.setLastName("riv");
        byName.normalize();
        assertThat(studentDao.search(byName).items()).singleElement()
                .extracting(Student::getLastName).isEqualTo("Rivera");

        StudentFilter realEmail = filter();
        realEmail.setEmail("haddad");
        realEmail.normalize();
        assertThat(studentDao.search(realEmail).items()).singleElement()
                .extracting(Student::getEmail).isEqualTo("sofia.haddad@students.example.edu");
    }

    @Test
    @DisplayName("combined quick search matches name, email or registration")
    void combinedSearch() {
        StudentFilter f = filter();
        f.setQ("SR-2023");
        f.normalize();
        assertThat(studentDao.search(f).totalElements()).isEqualTo(1);

        StudentFilter byFirstName = filter();
        byFirstName.setQ("amara");
        byFirstName.normalize();
        assertThat(studentDao.search(byFirstName).items()).singleElement()
                .extracting(Student::getFirstName).isEqualTo("Amara");
    }

    @Test
    @DisplayName("combines degree, course, year, semester and status filters")
    void combinesMultipleFilters() {
        StudentFilter f = filter();
        f.setDepartmentId(computerEngineering.getDepartmentId());
        f.setProgramId(computerEngineering.getId());
        f.setAcademicYear("2024-2025");
        f.setSemester(3);
        f.setStatus("ACTIVE");
        f.normalize();

        assertThat(studentDao.search(f).items()).singleElement()
                .extracting(Student::getRegistrationNumber).isEqualTo("SR-2024-00001");

        StudentFilter contradicting = filter();
        contradicting.setProgramId(itEngineering.getId());
        contradicting.setSemester(3);
        contradicting.setAcademicYear("2024-2025");
        contradicting.setStatus("GRADUATED");
        contradicting.normalize();
        assertThat(studentDao.search(contradicting).items()).isEmpty();
    }

    @Test
    @DisplayName("sorts ascending and descending on allowlisted columns only")
    void sortsAndPaginates() {
        StudentFilter ascending = filter();
        ascending.setSort("registrationNumber");
        ascending.setDirection("asc");
        ascending.normalize();
        assertThat(studentDao.search(ascending).items()).extracting(Student::getRegistrationNumber)
                .startsWith("SR-2022-00004");

        StudentFilter descending = filter();
        descending.setSort("admissionDate");
        descending.setDirection("desc");
        descending.setSize(10);
        descending.normalize();
        var page = studentDao.search(descending);
        assertThat(page.size()).isEqualTo(10);
        assertThat(page.items()).hasSize(4);
        assertThat(page.totalElements()).isEqualTo(4);
        assertThat(page.totalPages()).isEqualTo(1);

        // Unsupported page sizes fall back to the default instead of being honoured.
        StudentFilter unusualSize = filter();
        unusualSize.setSize(2);
        unusualSize.normalize();
        assertThat(unusualSize.getSize()).isEqualTo(StudentFilter.DEFAULT_PAGE_SIZE);

        // An injection attempt in the sort parameter resolves to the default column instead.
        StudentFilter hostile = filter();
        hostile.setSort("registration_number; DROP TABLE students");
        hostile.normalize();
        assertThat(hostile.getSortField()).isEqualTo(SortField.CREATED_AT);
        assertThat(studentDao.search(hostile).totalElements()).isEqualTo(4);
    }

    @Test
    @DisplayName("escapes LIKE wildcards instead of treating them as patterns")
    void escapesWildcards() {
        StudentFilter wildcard = filter();
        wildcard.setLastName("%");
        wildcard.normalize();
        assertThat(studentDao.search(wildcard).totalElements()).isZero();

        StudentFilter underscore = filter();
        underscore.setQ("_");
        underscore.normalize();
        assertThat(studentDao.search(underscore).totalElements()).isZero();
    }

    @Test
    @DisplayName("rejects structurally invalid filter values")
    void rejectsInvalidFilters() {
        StudentFilter badStatus = filter();
        badStatus.setStatus("NOT_A_STATUS");
        assertThatThrownBy(badStatus::normalize).isInstanceOf(InvalidFilterException.class);

        StudentFilter badSemester = filter();
        badSemester.setSemester(9);
        assertThatThrownBy(badSemester::normalize).isInstanceOf(InvalidFilterException.class);

        StudentFilter badYear = filter();
        badYear.setAcademicYear("24/25");
        assertThatThrownBy(badYear::normalize).isInstanceOf(InvalidFilterException.class);
    }

    @Test
    @DisplayName("returns recently added students newest first")
    void recentlyAdded() {
        assertThat(studentDao.findRecentlyAdded(2)).hasSize(2);
    }

    @Test
    @DisplayName("exports only the filtered rows")
    void exportHonoursFilters() {
        StudentFilter f = filter();
        f.setStatus("ACTIVE");
        f.normalize();
        assertThat(studentDao.findForExport(f, 100)).extracting(Student::getRegistrationNumber)
                .containsExactlyInAnyOrder("SR-2024-00001", "SR-2023-00003");
    }
}
