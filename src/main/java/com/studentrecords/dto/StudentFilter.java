package com.studentrecords.dto;

import com.studentrecords.dao.SortField;
import com.studentrecords.exception.InvalidFilterException;
import com.studentrecords.model.StudentStatus;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Bound from query parameters on the records page. {@link #normalize()} clamps and
 * validates every value once, so the DAO always receives safe, bounded input.
 */
public class StudentFilter {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final Set<Integer> ALLOWED_PAGE_SIZES = Set.of(10, 20, 50, 100);
    private static final Pattern ACADEMIC_YEAR = Pattern.compile("^\\d{4}-\\d{4}$");
    private static final int MAX_TERM_LENGTH = 100;

    private String q;
    private String registrationNumber;
    private String firstName;
    private String lastName;
    private String email;
    private Long departmentId;
    private Long programId;
    private String academicYear;
    private Integer semester;
    private String status;

    private int page = 1;
    private int size = DEFAULT_PAGE_SIZE;
    private String sort = "createdAt";
    private String direction = "desc";

    private SortField sortField = SortField.CREATED_AT;

    /**
     * Trims, clamps and validates filter values.
     *
     * @throws InvalidFilterException when a filter value is structurally invalid
     */
    public void normalize() {
        q = cleanText(q);
        registrationNumber = cleanText(registrationNumber);
        firstName = cleanText(firstName);
        lastName = cleanText(lastName);
        email = cleanText(email);

        if (page < 1) {
            page = 1;
        }
        if (!ALLOWED_PAGE_SIZES.contains(size)) {
            size = DEFAULT_PAGE_SIZE;
        }
        direction = "asc".equalsIgnoreCase(direction) ? "asc" : "desc";
        sortField = SortField.fromKey(sort);
        sort = sortField.getKey();

        if (status != null && !status.isBlank()) {
            try {
                status = StudentStatus.fromValue(status).name();
            } catch (IllegalArgumentException ex) {
                throw new InvalidFilterException("Unknown status filter. Allowed values: ACTIVE, INACTIVE, GRADUATED, SUSPENDED.");
            }
        } else {
            status = null;
        }

        if (semester != null && (semester < 1 || semester > 8)) {
            throw new InvalidFilterException("The semester filter must be between 1 and 8.");
        }
        if (academicYear != null && !academicYear.isBlank()) {
            academicYear = academicYear.trim();
            if (!ACADEMIC_YEAR.matcher(academicYear).matches()) {
                throw new InvalidFilterException("The academic year filter must use the YYYY-YYYY format.");
            }
        } else {
            academicYear = null;
        }
    }

    private static String cleanText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > MAX_TERM_LENGTH ? trimmed.substring(0, MAX_TERM_LENGTH) : trimmed;
    }

    /** Offset for the current page, computed in 64-bit to stay correct for large datasets. */
    public long offset() {
        return (long) (page - 1) * size;
    }

    public boolean hasFilters() {
        return q != null || registrationNumber != null || firstName != null || lastName != null || email != null
                || departmentId != null || programId != null || academicYear != null || semester != null || status != null;
    }

    /** Query parameters preserved on pagination, sorting and export links. */
    public Map<String, String> toQueryParams() {
        Map<String, String> params = new LinkedHashMap<>();
        putIfPresent(params, "q", q);
        putIfPresent(params, "registrationNumber", registrationNumber);
        putIfPresent(params, "firstName", firstName);
        putIfPresent(params, "lastName", lastName);
        putIfPresent(params, "email", email);
        putIfPresent(params, "departmentId", departmentId);
        putIfPresent(params, "programId", programId);
        putIfPresent(params, "academicYear", academicYear);
        putIfPresent(params, "semester", semester);
        putIfPresent(params, "status", status);
        putIfPresent(params, "size", size);
        putIfPresent(params, "sort", sort);
        putIfPresent(params, "direction", direction);
        return params;
    }

    private static void putIfPresent(Map<String, String> params, String key, Object value) {
        if (value != null && !value.toString().isBlank()) {
            params.put(key, value.toString());
        }
    }

    public String getQ() {
        return q;
    }

    public void setQ(String q) {
        this.q = q;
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }

    public String getSort() {
        return sort;
    }

    public void setSort(String sort) {
        this.sort = sort;
    }

    public String getDirection() {
        return direction;
    }

    public void setDirection(String direction) {
        this.direction = direction;
    }

    /** Resolved, allowlisted sort column. */
    public SortField getSortField() {
        return sortField;
    }
}
