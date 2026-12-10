package com.studentrecords.service;

import com.studentrecords.config.AppProperties;
import com.studentrecords.dao.ProgramDao;
import com.studentrecords.dao.StudentDao;
import com.studentrecords.dao.UserDao;
import com.studentrecords.dto.RegistrationForm;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.model.AppUser;
import com.studentrecords.model.Program;
import com.studentrecords.model.Student;
import com.studentrecords.model.StudentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    @Mock
    private UserDao userDao;

    @Mock
    private StudentDao studentDao;

    @Mock
    private ProgramDao programDao;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private AppProperties properties;
    private RegistrationService service;

    @BeforeEach
    void setUp() {
        properties = new AppProperties();
        properties.setTeacherSignupCode("INVITE-2026");
        service = new RegistrationService(userDao, studentDao, programDao, passwordEncoder, properties);
    }

    @Test
    void registersStudentWithGeneratedRegistrationNumber() {
        when(userDao.existsByEmail("amara@students.example.edu")).thenReturn(false);
        when(studentDao.findByEmail("amara@students.example.edu")).thenReturn(Optional.empty());
        when(programDao.findByCode("BECMP")).thenReturn(Optional.of(program(5L)));
        when(studentDao.nextRegistrationNumber(anyInt())).thenReturn("STU-2026-0001");
        when(studentDao.insert(any(Student.class))).thenReturn(42L);
        when(userDao.insert(any(AppUser.class))).thenAnswer(invocation -> {
            AppUser saved = invocation.getArgument(0);
            saved.setId(11L);
            return 11L;
        });

        AppUser created = service.register(form("STUDENT", "amara@students.example.edu"));

        ArgumentCaptor<Student> studentCaptor = ArgumentCaptor.forClass(Student.class);
        verify(studentDao).insert(studentCaptor.capture());
        Student savedStudent = studentCaptor.getValue();
        assertThat(savedStudent.getRegistrationNumber()).isEqualTo("STU-2026-0001");
        assertThat(savedStudent.getFirstName()).isEqualTo("Avery");
        assertThat(savedStudent.getLastName()).isEqualTo("Nakamura");
        assertThat(savedStudent.getEmail()).isEqualTo("amara@students.example.edu");
        assertThat(savedStudent.getProgramId()).isEqualTo(5L);
        assertThat(savedStudent.getStatus()).isEqualTo(StudentStatus.ACTIVE);
        assertThat(savedStudent.getSemester()).isEqualTo(1);

        ArgumentCaptor<AppUser> userCaptor = ArgumentCaptor.forClass(AppUser.class);
        verify(userDao).insert(userCaptor.capture());
        AppUser savedUser = userCaptor.getValue();
        assertThat(savedUser.getRole()).isEqualTo("ROLE_STUDENT");
        assertThat(savedUser.getStudentId()).isEqualTo(42L);
        assertThat(savedUser.getEmail()).isEqualTo("amara@students.example.edu");
        assertThat(savedUser.isEnabled()).isTrue();
        assertThat(passwordEncoder.matches("Secret123!", savedUser.getPasswordHash())).isTrue();
        assertThat(created.getId()).isEqualTo(11L);
    }

    @Test
    void linksExistingStudentRecordWithoutGeneratingAnotherId() {
        Student existing = student(7L, "SR-2024-00007", "amara@students.example.edu");
        existing.setDateOfBirth(LocalDate.of(2002, 3, 14));
        when(userDao.existsByEmail("amara@students.example.edu")).thenReturn(false);
        when(studentDao.findByEmail("amara@students.example.edu")).thenReturn(Optional.of(existing));
        when(userDao.findByStudentId(7L)).thenReturn(Optional.empty());
        when(userDao.insert(any(AppUser.class))).thenReturn(3L);

        AppUser created = service.register(form("STUDENT", "amara@students.example.edu"));

        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(userDao).insert(captor.capture());
        assertThat(captor.getValue().getRole()).isEqualTo("ROLE_STUDENT");
        assertThat(captor.getValue().getStudentId()).isEqualTo(7L);
        assertThat(created.getStudentId()).isEqualTo(7L);
        verify(studentDao, never()).insert(any(Student.class));
        verify(studentDao, never()).nextRegistrationNumber(anyInt());
    }

    @Test
    void registersTeacherAccountWithoutStudentRecord() {
        when(userDao.existsByEmail("teacher@campus.edu")).thenReturn(false);
        when(userDao.insert(any(AppUser.class))).thenReturn(4L);

        AppUser created = service.register(form("TEACHER", "teacher@campus.edu"));

        assertThat(created.getRole()).isEqualTo("ROLE_TEACHER");
        assertThat(created.getStudentId()).isNull();
        verify(studentDao, never()).findByEmail(any());
        verify(programDao, never()).findByCode(any());
    }

    @Test
    void rejectsTeacherSignupWithoutInviteCode() {
        RegistrationForm form = form("TEACHER", "teacher@campus.edu");
        form.setTeacherInviteCode("");

        assertThatThrownBy(() -> service.register(form))
                .isInstanceOf(BusinessValidationException.class)
                .extracting("field").isEqualTo("teacherInviteCode");
        verify(userDao, never()).insert(any(AppUser.class));
    }

    @Test
    void rejectsTeacherSignupWithWrongInviteCode() {
        RegistrationForm form = form("TEACHER", "teacher@campus.edu");
        form.setTeacherInviteCode("WRONG-CODE");

        assertThatThrownBy(() -> service.register(form))
                .isInstanceOf(BusinessValidationException.class)
                .extracting("field").isEqualTo("teacherInviteCode");
        verify(userDao, never()).insert(any(AppUser.class));
    }

    @Test
    void rejectsTeacherSignupWhenRegistrationIsClosed() {
        properties.setTeacherSignupCode("");

        assertThatThrownBy(() -> service.register(form("TEACHER", "teacher@campus.edu")))
                .isInstanceOf(BusinessValidationException.class)
                .extracting("field").isEqualTo("teacherInviteCode");
        verify(userDao, never()).insert(any(AppUser.class));
    }

    @Test
    void rejectsExistingRecordClaimWithWrongDateOfBirth() {
        Student existing = student(7L, "SR-2024-00007", "amara@students.example.edu");
        existing.setDateOfBirth(LocalDate.of(2002, 3, 14));
        when(userDao.existsByEmail("amara@students.example.edu")).thenReturn(false);
        when(studentDao.findByEmail("amara@students.example.edu")).thenReturn(Optional.of(existing));
        RegistrationForm form = form("STUDENT", "amara@students.example.edu");
        form.setDateOfBirth(LocalDate.of(1999, 1, 1));

        assertThatThrownBy(() -> service.register(form))
                .isInstanceOf(BusinessValidationException.class)
                .extracting("field").isEqualTo("dateOfBirth");
        verify(userDao, never()).insert(any(AppUser.class));
    }

    @Test
    void rejectsAdministratorAccountType() {
        assertThatThrownBy(() -> service.register(form("ADMIN", "registrar@campus.edu")))
                .isInstanceOf(BusinessValidationException.class)
                .extracting("field").isEqualTo("accountType");
        verify(userDao, never()).insert(any(AppUser.class));
    }

    @Test
    void rejectsDuplicateEmail() {
        when(userDao.existsByEmail("registrar@campus.edu")).thenReturn(true);

        assertThatThrownBy(() -> service.register(form("TEACHER", "registrar@campus.edu")))
                .isInstanceOf(BusinessValidationException.class)
                .extracting("field").isEqualTo("email");
        verify(userDao, never()).insert(any(AppUser.class));
    }

    @Test
    void rejectsMismatchedPasswords() {
        RegistrationForm form = form("TEACHER", "registrar@campus.edu");
        form.setConfirmPassword("Different123!");

        assertThatThrownBy(() -> service.register(form))
                .isInstanceOf(BusinessValidationException.class)
                .extracting("field").isEqualTo("confirmPassword");
        verify(userDao, never()).insert(any(AppUser.class));
    }

    @Test
    void rejectsStudentRegistrationWithoutDateOfBirth() {
        RegistrationForm form = form("STUDENT", "nobody@students.example.edu");
        form.setDateOfBirth(null);
        when(userDao.existsByEmail("nobody@students.example.edu")).thenReturn(false);
        when(studentDao.findByEmail("nobody@students.example.edu")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.register(form))
                .isInstanceOf(BusinessValidationException.class)
                .extracting("field").isEqualTo("dateOfBirth");
        verify(studentDao, never()).insert(any(Student.class));
        verify(userDao, never()).insert(any(AppUser.class));
    }

    private static RegistrationForm form(String accountType, String email) {
        RegistrationForm form = new RegistrationForm();
        form.setFullName("Avery Nakamura");
        form.setEmail(email);
        form.setPassword("Secret123!");
        form.setConfirmPassword("Secret123!");
        form.setAccountType(accountType);
        form.setPhone("+91 98765 43210");
        form.setTeacherInviteCode("INVITE-2026");
        form.setDateOfBirth(LocalDate.of(2002, 3, 14));
        return form;
    }

    private static Program program(long id) {
        Program program = new Program();
        program.setId(id);
        program.setProgramCode("BECMP");
        program.setProgramName("Computer Engineering");
        program.setActive(true);
        return program;
    }

    private static Student student(long id, String registrationNumber, String email) {
        Student student = new Student();
        student.setId(id);
        student.setRegistrationNumber(registrationNumber);
        student.setEmail(email);
        return student;
    }
}
