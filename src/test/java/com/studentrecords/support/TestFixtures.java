package com.studentrecords.support;

import com.studentrecords.dto.StudentForm;
import com.studentrecords.model.Student;
import com.studentrecords.model.StudentStatus;

import java.time.LocalDate;

/** Builders for deterministic test data. */
public final class TestFixtures {

    private TestFixtures() {
    }

    public static Student student(String registrationNumber, String email, long programId) {
        return student(registrationNumber, email, programId, StudentStatus.ACTIVE, "2024-2025", 3,
                "Avery", "Nakamura");
    }

    public static Student student(String registrationNumber, String email, long programId, StudentStatus status,
                                  String academicYear, int semester, String firstName, String lastName) {
        Student student = new Student();
        student.setRegistrationNumber(registrationNumber);
        student.setFirstName(firstName);
        student.setLastName(lastName);
        student.setEmail(email);
        student.setPhone("+1 555 0100");
        student.setDateOfBirth(LocalDate.of(2002, 3, 14));
        student.setProgramId(programId);
        student.setAcademicYear(academicYear);
        student.setSemester(semester);
        student.setAdmissionDate(LocalDate.of(2024, 9, 1));
        student.setStatus(status);
        student.setAddressLine1("12 Campus Road");
        student.setCity("Springfield");
        student.setState("Northshire");
        student.setPostalCode("48123");
        return student;
    }

    public static StudentForm form(String registrationNumber, String email, long departmentId, long programId) {
        StudentForm form = new StudentForm();
        form.setRegistrationNumber(registrationNumber);
        form.setFirstName("Avery");
        form.setLastName("Nakamura");
        form.setEmail(email);
        form.setPhone("+1 555 0100");
        form.setDateOfBirth(LocalDate.of(2002, 3, 14));
        form.setDepartmentId(departmentId);
        form.setProgramId(programId);
        form.setAcademicYear("2024-2025");
        form.setSemester(3);
        form.setAdmissionDate(LocalDate.of(2024, 9, 1));
        form.setStatus(StudentStatus.ACTIVE.name());
        form.setAddressLine1("12 Campus Road");
        form.setCity("Springfield");
        form.setState("Northshire");
        form.setPostalCode("48123");
        return form;
    }
}
