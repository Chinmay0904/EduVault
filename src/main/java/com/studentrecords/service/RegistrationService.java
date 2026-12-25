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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;

/**
 * Creates self-service accounts.
 *
 * <ul>
 *   <li>TEACHER accounts manage the registry and land in the admin panel.</li>
 *   <li>STUDENT accounts sign up directly. If a student record already exists for
 *       the email it is linked; otherwise a record is created with a generated
 *       registration number ({@code STU-YYYY-####}) and the Computer Engineering course.</li>
 * </ul>
 */
@Service
public class RegistrationService {

    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);

    private static final Map<String, String> ROLE_BY_ACCOUNT_TYPE = Map.of(
            "TEACHER", "ROLE_TEACHER",
            "STUDENT", "ROLE_STUDENT");

    private static final String DEFAULT_PROGRAM_CODE = "BECMP";
    private static final String DEFAULT_PHONE = "Not provided";
    private static final int MINIMUM_STUDENT_AGE = 15;

    private final UserDao userDao;
    private final StudentDao studentDao;
    private final ProgramDao programDao;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;

    public RegistrationService(UserDao userDao, StudentDao studentDao, ProgramDao programDao,
                               PasswordEncoder passwordEncoder, AppProperties properties) {
        this.userDao = userDao;
        this.studentDao = studentDao;
        this.programDao = programDao;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Transactional
    public AppUser register(RegistrationForm form) {
        String accountType = form.getAccountType() == null ? "" : form.getAccountType().trim().toUpperCase(Locale.ROOT);
        String role = ROLE_BY_ACCOUNT_TYPE.get(accountType);
        if (role == null) {
            throw new BusinessValidationException("accountType", "Choose a teacher or student account.");
        }
        if ("ROLE_TEACHER".equals(role)) {
            verifyTeacherInviteCode(form.getTeacherInviteCode());
        }
        if (form.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessValidationException("password", "Use a password of at most 72 UTF-8 bytes.");
        }
        if (!form.getPassword().equals(form.getConfirmPassword())) {
            throw new BusinessValidationException("confirmPassword", "The two passwords do not match.");
        }

        String email = form.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userDao.existsByEmail(email)) {
            throw new BusinessValidationException("email", "An account already exists for this email address.");
        }

        Long studentId = "ROLE_STUDENT".equals(role) ? studentIdFor(form, email) : null;

        AppUser user = new AppUser();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(form.getPassword()));
        user.setFullName(form.getFullName().trim());
        user.setRole(role);
        user.setEnabled(true);
        user.setStudentId(studentId);

        try {
            userDao.insert(user);
        } catch (DuplicateKeyException ex) {
            // Covers the race between the uniqueness check and the insert.
            throw new BusinessValidationException("email", "An account already exists for this email address.");
        }
        log.info("Registered {} account", role);
        return user;
    }

    /**
     * Links an existing record only when the supplied date of birth matches it, or
     * creates a new student record. Email alone must never be enough to claim a record.
     */
    private Long studentIdFor(RegistrationForm form, String email) {
        Student existing = studentDao.findByEmail(email).orElse(null);
        if (form.getDateOfBirth() == null) {
            throw new BusinessValidationException("dateOfBirth", "Enter your date of birth.");
        }
        if (existing != null) {
            if (!form.getDateOfBirth().equals(existing.getDateOfBirth())) {
                throw new BusinessValidationException("dateOfBirth",
                        "We could not verify that student record. Check your date of birth or ask your teacher for help.");
            }
            if (userDao.findByStudentId(existing.getId()).isPresent()) {
                throw new BusinessValidationException("email",
                        "An account already exists for this student record.");
            }
            return existing.getId();
        }

        validateNewStudentProfile(form);
        if (trimToNull(form.getPhone()) != null && !form.getPhone().trim().matches("^\\+?[0-9][0-9 ()-]{6,19}$")) {
            throw new BusinessValidationException("phone", "Enter a phone number including the area code.");
        }
        Program program = programDao.findByCode(DEFAULT_PROGRAM_CODE)
                .or(() -> programDao.findActive().stream().findFirst())
                .orElseThrow(() -> new BusinessValidationException("accountType",
                        "Student registration is not available because no course is configured."));

        String[] names = splitName(form.getFullName());
        Student student = new Student();
        student.setRegistrationNumber(studentDao.nextRegistrationNumber(LocalDate.now().getYear()));
        student.setFirstName(names[0]);
        student.setLastName(names[1]);
        student.setEmail(email);
        student.setPhone(trimToNull(form.getPhone()) == null ? DEFAULT_PHONE : form.getPhone().trim());
        student.setDateOfBirth(form.getDateOfBirth());
        student.setProgramId(program.getId());
        student.setAcademicYear(currentAcademicYear());
        student.setSemester(1);
        student.setAdmissionDate(LocalDate.now());
        student.setStatus(StudentStatus.ACTIVE);

        try {
            return studentDao.insert(student);
        } catch (DuplicateKeyException ex) {
            throw new BusinessValidationException("email", "A student record already exists for this email address.");
        }
    }

    private void validateNewStudentProfile(RegistrationForm form) {
        String[] names = splitName(form.getFullName());
        if (names[1].isEmpty()) {
            throw new BusinessValidationException("fullName", "Enter both your first and last name.");
        }
        if (names[0].length() > 60 || names[1].length() > 60) {
            throw new BusinessValidationException("fullName",
                    "First and last names must each be at most 60 characters.");
        }
        LocalDate dateOfBirth = form.getDateOfBirth();
        if (dateOfBirth == null) {
            throw new BusinessValidationException("dateOfBirth", "Enter your date of birth.");
        }
        if (dateOfBirth.isAfter(LocalDate.now().minusYears(MINIMUM_STUDENT_AGE))) {
            throw new BusinessValidationException("dateOfBirth",
                    "Students must be at least " + MINIMUM_STUDENT_AGE + " years old.");
        }
    }

    /**
     * Teacher accounts are invite-only. Set a fixed code in the configuration and share
     * it with staff so only people who know the code can register a teacher account.
     */
    private void verifyTeacherInviteCode(String submitted) {
        String configured = properties.getTeacherSignupCode();
        if (configured == null || configured.isBlank()) {
            throw new BusinessValidationException("teacherInviteCode",
                    "Teacher registration is currently closed. Ask an existing teacher for access.");
        }
        if (submitted == null || submitted.isBlank()) {
            throw new BusinessValidationException("teacherInviteCode", "Enter the teacher invite code.");
        }
        boolean matches = MessageDigest.isEqual(
                configured.trim().getBytes(StandardCharsets.UTF_8),
                submitted.trim().getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            throw new BusinessValidationException("teacherInviteCode",
                    "That teacher invite code is not valid.");
        }
    }

    /** Splits "First Middle Last" into first name and the remaining last name. */
    private static String[] splitName(String fullName) {
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return new String[]{parts[0], ""};
        }
        return new String[]{parts[0], String.join(" ", java.util.Arrays.copyOfRange(parts, 1, parts.length))};
    }

    private static String currentAcademicYear() {
        LocalDate today = LocalDate.now();
        int start = today.getMonthValue() >= 8 ? today.getYear() : today.getYear() - 1;
        return start + "-" + (start + 1);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
