package com.studentrecords.service;

import com.studentrecords.dao.DepartmentDao;
import com.studentrecords.dao.ProgramDao;
import com.studentrecords.dao.StudentDao;
import com.studentrecords.dao.UserDao;
import com.studentrecords.dto.PageResult;
import com.studentrecords.dto.StudentFilter;
import com.studentrecords.dto.StudentForm;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.exception.DuplicateEmailException;
import com.studentrecords.exception.DuplicateRegistrationNumberException;
import com.studentrecords.exception.StudentNotFoundException;
import com.studentrecords.model.Program;
import com.studentrecords.model.Student;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Business rules for student records: reference-data checks, uniqueness, cross-field
 * validation and transactional writes.
 */
@Service
public class StudentService {

    private static final Logger log = LoggerFactory.getLogger(StudentService.class);
    private static final int MINIMUM_ADMISSION_AGE = 15;
    private static final int MAX_ACADEMIC_YEAR_SPAN = 1;

    private final StudentDao studentDao;
    private final ProgramDao programDao;
    private final DepartmentDao departmentDao;
    private final UserDao userDao;

    public StudentService(StudentDao studentDao, ProgramDao programDao, DepartmentDao departmentDao,
                          UserDao userDao) {
        this.studentDao = studentDao;
        this.programDao = programDao;
        this.departmentDao = departmentDao;
        this.userDao = userDao;
    }

    /** Runs the validated search. Filter values are normalised before any SQL is executed. */
    @Transactional(readOnly = true)
    public PageResult<Student> search(StudentFilter filter) {
        filter.normalize();
        return studentDao.search(filter);
    }

    @Transactional(readOnly = true)
    public Student requireStudent(long id) {
        return studentDao.findById(id).orElseThrow(() -> new StudentNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public List<Student> recentStudents(int limit) {
        return studentDao.findRecentlyAdded(Math.max(1, limit));
    }

    @Transactional(readOnly = true)
    public Set<String> academicYears() {
        return studentDao.findAcademicYears();
    }

    /**
     * Creates a student inside a single transaction.
     *
     * @throws DuplicateRegistrationNumberException when the registration number is taken
     * @throws DuplicateEmailException              when the email is already registered
     * @throws BusinessValidationException          when reference data or date rules fail
     */
    @Transactional
    public long create(StudentForm form) {
        validateAgainstReferenceData(form);
        ensureUnique(form, null);

        Student student = form.toStudent();
        try {
            long id = studentDao.insert(student);
            log.info("Created student id={}", id);
            return id;
        } catch (DataIntegrityViolationException ex) {
            // Closes the race between the uniqueness check and the insert.
            throw translateConstraintViolation(ex, form);
        }
    }

    /**
     * Updates an existing student transactionally. Optional fields left blank keep their
     * stored values (see {@link StudentForm#mergeInto(Student)}).
     */
    @Transactional
    public void update(long id, StudentForm form) {
        Student existing = requireStudent(id);
        validateAgainstReferenceData(form);
        ensureUnique(form, id);

        Student merged = form.mergeInto(existing);
        try {
            int updated = studentDao.update(merged);
            if (updated == 0) {
                throw new StudentNotFoundException(id);
            }
            log.info("Updated student id={}", id);
        } catch (DataIntegrityViolationException ex) {
            throw translateConstraintViolation(ex, form);
        }
    }

    /** Changes enrolment status and keeps the linked student login in sync. */
    @Transactional
    public void setStatus(long id, com.studentrecords.model.StudentStatus status) {
        requireStudent(id);
        studentDao.updateStatus(id, status);
        userDao.setEnabledByStudentId(id, status == com.studentrecords.model.StudentStatus.ACTIVE);
        log.info("Set student id={} status={}", id, status);
    }

    @Transactional
    public void delete(long id) {
        int deleted = studentDao.deleteById(id);
        if (deleted == 0) {
            throw new StudentNotFoundException(id);
        }
        log.info("Deleted student id={}", id);
    }

    private void ensureUnique(StudentForm form, Long currentId) {
        studentDao.findByRegistrationNumber(form.getRegistrationNumber())
                .filter(found -> !found.getId().equals(currentId))
                .ifPresent(found -> {
                    throw new DuplicateRegistrationNumberException(form.getRegistrationNumber());
                });

        studentDao.findByEmail(form.getEmail())
                .filter(found -> !found.getId().equals(currentId))
                .ifPresent(found -> {
                    throw new DuplicateEmailException(form.getEmail());
                });
    }

    private void validateAgainstReferenceData(StudentForm form) {
        Program program = programDao.findById(form.getProgramId())
                .orElseThrow(() -> new BusinessValidationException("programId", "The selected course does not exist."));
        if (!program.isActive()) {
            throw new BusinessValidationException("programId", "The selected course is no longer accepting students.");
        }
        boolean departmentExists = form.getDepartmentId() != null
                && departmentDao.findById(form.getDepartmentId()).isPresent();
        if (!departmentExists) {
            throw new BusinessValidationException("departmentId", "The selected degree does not exist.");
        }
        if (!program.getDepartmentId().equals(form.getDepartmentId())) {
            throw new BusinessValidationException("programId", "The selected course does not belong to the chosen degree.");
        }
        validateAcademicFields(form, program);
    }

    static void validateAcademicFields(StudentForm form, Program program) {
        if (program.getDurationYears() > 0 && form.getSemester() > program.getSemesterLimit()) {
            throw new BusinessValidationException("semester", "Semester exceeds the course duration.");
        }
        if (form.getDateOfBirth() != null && !form.getDateOfBirth().isAfter(LocalDate.of(1900, 1, 1))) {
            throw new BusinessValidationException("dateOfBirth", "Date of birth must be after 1900-01-01.");
        }
        validateAcademicYear(form.getAcademicYear());
        validateDates(form.getDateOfBirth(), form.getAdmissionDate());
    }

    private static void validateAcademicYear(String academicYear) {
        String[] parts = academicYear.split("-");
        if (parts.length != 2) {
            throw new BusinessValidationException("academicYear", "Academic year must look like 2024-2025.");
        }
        try {
            int start = Integer.parseInt(parts[0]);
            int end = Integer.parseInt(parts[1]);
            if (end - start != MAX_ACADEMIC_YEAR_SPAN) {
                throw new BusinessValidationException("academicYear", "Academic year must span two consecutive years, e.g. 2024-2025.");
            }
        } catch (NumberFormatException ex) {
            throw new BusinessValidationException("academicYear", "Academic year must look like 2024-2025.");
        }
    }

    private static void validateDates(LocalDate dateOfBirth, LocalDate admissionDate) {
        if (dateOfBirth != null && dateOfBirth.isAfter(LocalDate.now())) {
            throw new BusinessValidationException("dateOfBirth", "Date of birth cannot be in the future.");
        }
        if (dateOfBirth != null && admissionDate != null
                && admissionDate.isBefore(dateOfBirth.plusYears(MINIMUM_ADMISSION_AGE))) {
            throw new BusinessValidationException("admissionDate",
                    "Admission date must be at least " + MINIMUM_ADMISSION_AGE + " years after the date of birth.");
        }
    }

    private BusinessValidationException translateConstraintViolation(DataIntegrityViolationException ex, StudentForm form) {
        String message = ex.getMostSpecificCause() == null ? "" : ex.getMostSpecificCause().getMessage();
        String lower = message == null ? "" : message.toLowerCase();
        if (lower.contains("ux_students_registration_number")) {
            return new DuplicateRegistrationNumberException(form.getRegistrationNumber());
        }
        if (lower.contains("ux_students_email_lower")) {
            return new DuplicateEmailException(form.getEmail());
        }
        log.warn("Constraint violation not mapped to a field");
        return new BusinessValidationException("registrationNumber",
                "The record could not be saved because it conflicts with existing data.");
    }
}
