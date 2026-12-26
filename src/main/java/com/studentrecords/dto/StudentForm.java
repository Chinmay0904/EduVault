package com.studentrecords.dto;

import com.studentrecords.model.Student;
import com.studentrecords.model.StudentStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * Backing object for the create/edit student forms. Every constraint here is enforced
 * on the server; the browser hints are a convenience only.
 */
public class StudentForm {

    @NotBlank(message = "Registration number is required")
    @Size(max = 32, message = "Registration number must be at most 32 characters")
    @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9/_-]{2,31}$",
            message = "Use 3-32 letters, digits, '-', '_' or '/'")
    private String registrationNumber;

    @NotBlank(message = "First name is required")
    @Size(max = 60, message = "First name must be at most 60 characters")
    @Pattern(regexp = "^[\\p{L}][\\p{L}\\p{M} .’'-]{0,59}$", message = "First name contains unsupported characters")
    private String firstName;

    @NotBlank(message = "Last name is required")
    @Size(max = 60, message = "Last name must be at most 60 characters")
    @Pattern(regexp = "^[\\p{L}][\\p{L}\\p{M} .’'-]{0,59}$", message = "Last name contains unsupported characters")
    private String lastName;

    @NotBlank(message = "Email address is required")
    @Size(max = 160, message = "Email must be at most 160 characters")
    @Email(message = "Enter a valid email address, e.g. name@university.edu")
    private String email;

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^\\+?[0-9][0-9 ()-]{6,19}$",
            message = "Enter a valid phone number (7-20 digits, may start with +)")
    private String phone;

    @NotNull(message = "Date of birth is required")
    @PastOrPresent(message = "Date of birth cannot be in the future")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateOfBirth;

    @NotNull(message = "Select a degree")
    private Long departmentId;

    @NotNull(message = "Select a course")
    private Long programId;

    @NotBlank(message = "Academic year is required")
    @Pattern(regexp = "^\\d{4}-\\d{4}$", message = "Use the format YYYY-YYYY, e.g. 2024-2025")
    private String academicYear;

    @NotNull(message = "Semester is required")
    @Min(value = 1, message = "Semester must be between 1 and 8")
    @Max(value = 8, message = "Semester must be between 1 and 8")
    private Integer semester;

    @NotNull(message = "Admission date is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate admissionDate;

    @NotBlank(message = "Select a student status")
    @Pattern(regexp = "^(ACTIVE|INACTIVE|GRADUATED|SUSPENDED)$", message = "Choose a valid student status")
    private String status;

    @Size(max = 160, message = "Address must be at most 160 characters")
    private String addressLine1;

    @Size(max = 80, message = "City must be at most 80 characters")
    private String city;

    @Size(max = 80, message = "State must be at most 80 characters")
    private String state;

    @Size(max = 12, message = "Postal code must be at most 12 characters")
    @Pattern(regexp = "^$|^[A-Za-z0-9 -]{3,12}$", message = "Postal code contains unsupported characters")
    private String postalCode;

    public StudentForm() {
    }

    public StudentForm(Student student) {
        this.registrationNumber = student.getRegistrationNumber();
        this.firstName = student.getFirstName();
        this.lastName = student.getLastName();
        this.email = student.getEmail();
        this.phone = student.getPhone();
        this.dateOfBirth = student.getDateOfBirth();
        this.departmentId = student.getDepartmentId();
        this.programId = student.getProgramId();
        this.academicYear = student.getAcademicYear();
        this.semester = student.getSemester();
        this.admissionDate = student.getAdmissionDate();
        this.status = student.getStatus() == null ? null : student.getStatus().name();
        this.addressLine1 = student.getAddressLine1();
        this.city = student.getCity();
        this.state = student.getState();
        this.postalCode = student.getPostalCode();
    }

    /** Maps the validated form to a new {@link Student} entity. */
    public Student toStudent() {
        Student student = new Student();
        applyTo(student);
        return student;
    }

    /**
     * Applies the form to an existing entity. Optional fields that were left blank
     * keep their stored value, so an edit can never silently null them out.
     */
    public Student mergeInto(Student existing) {
        // Capture stored optional values first: applyTo() overwrites them with the form values.
        String storedAddress = existing.getAddressLine1();
        String storedCity = existing.getCity();
        String storedState = existing.getState();
        String storedPostalCode = existing.getPostalCode();

        applyTo(existing);

        existing.setAddressLine1(firstNonBlank(addressLine1, storedAddress));
        existing.setCity(firstNonBlank(city, storedCity));
        existing.setState(firstNonBlank(state, storedState));
        existing.setPostalCode(firstNonBlank(postalCode, storedPostalCode));
        return existing;
    }

    private void applyTo(Student student) {
        student.setRegistrationNumber(registrationNumber);
        student.setFirstName(firstName);
        student.setLastName(lastName);
        student.setEmail(email);
        student.setPhone(phone);
        student.setDateOfBirth(dateOfBirth);
        student.setProgramId(programId);
        student.setAcademicYear(academicYear);
        student.setSemester(semester);
        student.setAdmissionDate(admissionDate);
        student.setStatus(status == null ? null : StudentStatus.fromValue(status));
        student.setAddressLine1(addressLine1);
        student.setCity(city);
        student.setState(state);
        student.setPostalCode(postalCode);
    }

    private static String firstNonBlank(String candidate, String fallback) {
        return (candidate == null || candidate.isBlank()) ? fallback : candidate;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(Long departmentId) {
        this.departmentId = departmentId;
    }

    public Long getProgramId() {
        return programId;
    }

    public void setProgramId(Long programId) {
        this.programId = programId;
    }

    public String getAcademicYear() {
        return academicYear;
    }

    public void setAcademicYear(String academicYear) {
        this.academicYear = academicYear;
    }

    public Integer getSemester() {
        return semester;
    }

    public void setSemester(Integer semester) {
        this.semester = semester;
    }

    public LocalDate getAdmissionDate() {
        return admissionDate;
    }

    public void setAdmissionDate(LocalDate admissionDate) {
        this.admissionDate = admissionDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getAddressLine1() {
        return addressLine1;
    }

    public void setAddressLine1(String addressLine1) {
        this.addressLine1 = addressLine1;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public void setPostalCode(String postalCode) {
        this.postalCode = postalCode;
    }
}
