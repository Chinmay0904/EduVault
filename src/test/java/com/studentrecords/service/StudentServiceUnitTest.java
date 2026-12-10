package com.studentrecords.service;

import com.studentrecords.dao.DepartmentDao;
import com.studentrecords.dao.ProgramDao;
import com.studentrecords.dao.StudentDao;
import com.studentrecords.dao.UserDao;
import com.studentrecords.dto.StudentForm;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.exception.DuplicateEmailException;
import com.studentrecords.exception.DuplicateRegistrationNumberException;
import com.studentrecords.exception.StudentNotFoundException;
import com.studentrecords.model.Department;
import com.studentrecords.model.Program;
import com.studentrecords.model.Student;
import com.studentrecords.model.StudentStatus;
import com.studentrecords.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentServiceUnitTest {

    private static final long PROGRAM_ID = 7L;
    private static final long DEPARTMENT_ID = 3L;

    @Mock
    private StudentDao studentDao;
    @Mock
    private ProgramDao programDao;
    @Mock
    private DepartmentDao departmentDao;
    @Mock
    private UserDao userDao;

    @InjectMocks
    private StudentService studentService;

    private Program program;

    @BeforeEach
    void setUp() {
        program = new Program();
        program.setId(PROGRAM_ID);
        program.setDepartmentId(DEPARTMENT_ID);
        program.setProgramCode("BECMP");
        program.setProgramName("Computer Engineering");
        program.setActive(true);
    }

    @Test
    @DisplayName("creates a student when both unique values are free")
    void createsValidStudent() {
        when(programDao.findById(PROGRAM_ID)).thenReturn(Optional.of(program));
        when(departmentDao.findById(DEPARTMENT_ID)).thenReturn(Optional.of(new Department(DEPARTMENT_ID, "BE", "Bachelor of Engineering (B.E.) / B.Tech")));
        when(studentDao.findByRegistrationNumber(anyString())).thenReturn(Optional.empty());
        when(studentDao.findByEmail(anyString())).thenReturn(Optional.empty());
        when(studentDao.insert(any(Student.class))).thenReturn(42L);

        long id = studentService.create(TestFixtures.form("SR-U-0001", "unit@students.example.edu", DEPARTMENT_ID, PROGRAM_ID));

        assertThat(id).isEqualTo(42L);
        verify(studentDao).insert(any(Student.class));
    }

    @Test
    @DisplayName("rejects a registration number already used by another student")
    void rejectsDuplicateRegistrationNumber() {
        Student existing = new Student();
        existing.setId(99L);
        existing.setRegistrationNumber("SR-U-0002");

        when(programDao.findById(PROGRAM_ID)).thenReturn(Optional.of(program));
        when(departmentDao.findById(DEPARTMENT_ID)).thenReturn(Optional.of(new Department(DEPARTMENT_ID, "BE", "Bachelor of Engineering (B.E.) / B.Tech")));
        when(studentDao.findByRegistrationNumber("SR-U-0002")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> studentService.create(
                TestFixtures.form("SR-U-0002", "unique@students.example.edu", DEPARTMENT_ID, PROGRAM_ID)))
                .isInstanceOf(DuplicateRegistrationNumberException.class);

        verify(studentDao, never()).insert(any(Student.class));
    }

    @Test
    @DisplayName("rejects an email already used by another student")
    void rejectsDuplicateEmail() {
        Student existing = new Student();
        existing.setId(99L);
        existing.setEmail("taken@students.example.edu");

        when(programDao.findById(PROGRAM_ID)).thenReturn(Optional.of(program));
        when(departmentDao.findById(DEPARTMENT_ID)).thenReturn(Optional.of(new Department(DEPARTMENT_ID, "BE", "Bachelor of Engineering (B.E.) / B.Tech")));
        when(studentDao.findByRegistrationNumber(anyString())).thenReturn(Optional.empty());
        when(studentDao.findByEmail("taken@students.example.edu")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> studentService.create(
                TestFixtures.form("SR-U-0003", "taken@students.example.edu", DEPARTMENT_ID, PROGRAM_ID)))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    @DisplayName("rejects inactive programs and unknown reference data")
    void rejectsInvalidReferenceData() {
        program.setActive(false);
        when(programDao.findById(PROGRAM_ID)).thenReturn(Optional.of(program));

        assertThatThrownBy(() -> studentService.create(
                TestFixtures.form("SR-U-0004", "inactive@students.example.edu", DEPARTMENT_ID, PROGRAM_ID)))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("no longer accepting");
    }

    @Test
    @DisplayName("rejects unknown programs")
    void rejectsMissingProgram() {
        when(programDao.findById(PROGRAM_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.create(
                TestFixtures.form("SR-U-0005", "missing@students.example.edu", DEPARTMENT_ID, PROGRAM_ID)))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("does not exist");
    }

    @Test
    @DisplayName("keeps stored optional values when the edit form leaves them blank")
    void mergeKeepsExistingOptionalValues() {
        Student existing = TestFixtures.student("SR-U-0006", "merge@students.example.edu", PROGRAM_ID);
        existing.setAddressLine1("Old address");
        existing.setCity("Old city");
        existing.setPostalCode("11111");

        StudentForm form = TestFixtures.form("SR-U-0006", "merge@students.example.edu", DEPARTMENT_ID, PROGRAM_ID);
        form.setAddressLine1("");
        form.setCity(null);
        form.setPostalCode("  ");

        Student merged = form.mergeInto(existing);

        assertThat(merged.getAddressLine1()).isEqualTo("Old address");
        assertThat(merged.getCity()).isEqualTo("Old city");
        assertThat(merged.getPostalCode()).isEqualTo("11111");
        assertThat(merged.getSemester()).isEqualTo(form.getSemester());
        assertThat(merged.getStatus()).isEqualTo(StudentStatus.ACTIVE);
    }

    @Test
    @DisplayName("reports a missing record when deleting")
    void deleteMissingStudent() {
        when(studentDao.deleteById(123L)).thenReturn(0);

        assertThatThrownBy(() -> studentService.delete(123L)).isInstanceOf(StudentNotFoundException.class);
    }

    @Test
    @DisplayName("reports a missing record when updating")
    void updateMissingStudent() {
        when(studentDao.findById(anyLong())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.update(5L,
                TestFixtures.form("SR-U-0007", "ghost@students.example.edu", DEPARTMENT_ID, PROGRAM_ID)))
                .isInstanceOf(StudentNotFoundException.class);
    }
}
