package com.studentrecords.dao;

/**
 * Explicit allowlist of sortable columns.
 *
 * <p>User input is resolved to one of these constants before it is placed in an
 * ORDER BY clause, which makes SQL injection through the sort parameter impossible.</p>
 */
public enum SortField {

    REGISTRATION_NUMBER("registrationNumber", "s.registration_number"),
    FIRST_NAME("firstName", "s.first_name"),
    LAST_NAME("lastName", "s.last_name"),
    NAME("name", "s.last_name"),
    EMAIL("email", "s.email"),
    DEPARTMENT("department", "d.department_name"),
    PROGRAM("program", "p.program_name"),
    ACADEMIC_YEAR("academicYear", "s.academic_year"),
    SEMESTER("semester", "s.semester"),
    ADMISSION_DATE("admissionDate", "s.admission_date"),
    STATUS("status", "s.status"),
    CREATED_AT("createdAt", "s.created_at"),
    UPDATED_AT("updatedAt", "s.updated_at");

    private final String key;
    private final String sqlColumn;

    SortField(String key, String sqlColumn) {
        this.key = key;
        this.sqlColumn = sqlColumn;
    }

    public String getKey() {
        return key;
    }

    /** Trusted SQL identifier; never derived from request input. */
    public String sqlColumn() {
        return sqlColumn;
    }

    /** Unknown keys fall back to the newest-first default instead of failing the page. */
    public static SortField fromKey(String key) {
        if (key != null) {
            for (SortField field : values()) {
                if (field.key.equalsIgnoreCase(key.trim())) {
                    return field;
                }
            }
        }
        return CREATED_AT;
    }
}
