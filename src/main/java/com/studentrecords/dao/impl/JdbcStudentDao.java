package com.studentrecords.dao.impl;

import com.studentrecords.dao.StudentDao;
import com.studentrecords.dto.PageResult;
import com.studentrecords.dto.StudentFilter;
import com.studentrecords.model.Student;
import com.studentrecords.model.StudentStatus;
import com.studentrecords.util.SqlUtils;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * All student SQL lives here. Every value is bound as a JDBC parameter and the only
 * dynamically composed SQL fragments are the WHERE clause built from a fixed set of
 * predicates and the ORDER BY column taken from the {@link com.studentrecords.dao.SortField}
 * allowlist.
 */
@Repository
public class JdbcStudentDao implements StudentDao {

    /**
     * Only the columns the application actually renders are selected - no SELECT *.
     * Program and department names come from joins, which keeps the read path N+1 free.
     */
    private static final String SELECT_COLUMNS = """
            s.id, s.registration_number, s.first_name, s.last_name, s.email, s.phone,
            s.date_of_birth, s.program_id, p.program_code, p.program_name,
            d.id AS department_id, d.department_code, d.department_name,
            s.academic_year, s.semester, s.admission_date, s.status,
            s.address_line1, s.city, s.state, s.postal_code,
            s.created_at, s.updated_at
            """;

    private static final String FROM_JOIN = """
            FROM students s
            JOIN programs p ON p.id = s.program_id
            JOIN departments d ON d.id = p.department_id
            """;

    private static final String INSERT_SQL = """
            INSERT INTO students (registration_number, first_name, last_name, email, phone,
                                  date_of_birth, program_id, academic_year, semester, admission_date,
                                  status, address_line1, city, state, postal_code, created_at, updated_at)
            VALUES (:registrationNumber, :firstName, :lastName, :email, :phone,
                    :dateOfBirth, :programId, :academicYear, :semester, :admissionDate,
                    :status, :addressLine1, :city, :state, :postalCode, now(), now())
            RETURNING id
            """;

    private static final String INSERT_BATCH_SQL = """
            INSERT INTO students (registration_number, first_name, last_name, email, phone,
                                  date_of_birth, program_id, academic_year, semester, admission_date,
                                  status, address_line1, city, state, postal_code, created_at, updated_at)
            VALUES (:registrationNumber, :firstName, :lastName, :email, :phone,
                    :dateOfBirth, :programId, :academicYear, :semester, :admissionDate,
                    :status, :addressLine1, :city, :state, :postalCode, now(), now())
            """;

    private static final String UPDATE_SQL = """
            UPDATE students SET
                registration_number = :registrationNumber,
                first_name          = :firstName,
                last_name           = :lastName,
                email               = :email,
                phone               = :phone,
                date_of_birth       = :dateOfBirth,
                program_id          = :programId,
                academic_year       = :academicYear,
                semester            = :semester,
                admission_date      = :admissionDate,
                status              = :status,
                address_line1       = :addressLine1,
                city                = :city,
                state               = :state,
                postal_code         = :postalCode,
                updated_at          = now()
            WHERE id = :id
            """;

    private static final RowMapper<Student> STUDENT_ROW_MAPPER = (rs, rowNum) -> mapStudent(rs);

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcStudentDao(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    static Student mapStudent(ResultSet rs) throws SQLException {
        Student student = new Student();
        student.setId(rs.getLong("id"));
        student.setRegistrationNumber(rs.getString("registration_number"));
        student.setFirstName(rs.getString("first_name"));
        student.setLastName(rs.getString("last_name"));
        student.setEmail(rs.getString("email"));
        student.setPhone(rs.getString("phone"));
        student.setDateOfBirth(rs.getObject("date_of_birth", java.time.LocalDate.class));
        student.setProgramId(rs.getObject("program_id", Long.class));
        student.setProgramCode(rs.getString("program_code"));
        student.setProgramName(rs.getString("program_name"));
        student.setDepartmentId(rs.getObject("department_id", Long.class));
        student.setDepartmentCode(rs.getString("department_code"));
        student.setDepartmentName(rs.getString("department_name"));
        student.setAcademicYear(rs.getString("academic_year"));
        student.setSemester(rs.getObject("semester", Integer.class));
        student.setAdmissionDate(rs.getObject("admission_date", java.time.LocalDate.class));
        student.setStatus(StudentStatus.fromValue(rs.getString("status")));
        student.setAddressLine1(rs.getString("address_line1"));
        student.setCity(rs.getString("city"));
        student.setState(rs.getString("state"));
        student.setPostalCode(rs.getString("postal_code"));
        OffsetDateTime createdAt = rs.getObject("created_at", OffsetDateTime.class);
        OffsetDateTime updatedAt = rs.getObject("updated_at", OffsetDateTime.class);
        student.setCreatedAt(createdAt == null ? null : createdAt.toInstant());
        student.setUpdatedAt(updatedAt == null ? null : updatedAt.toInstant());
        return student;
    }

    @Override
    public long insert(Student student) {
        Long id = jdbc.queryForObject(INSERT_SQL, paramsFor(student), Long.class);
        if (id == null) {
            throw new IllegalStateException("Insert did not return a generated id");
        }
        student.setId(id);
        return id;
    }

    @Override
    public String nextRegistrationNumber(int year) {
        // Sequence values are unique across sessions. Skip numbers already assigned by a teacher.
        while (true) {
            Long next = jdbc.queryForObject("SELECT nextval('student_registration_seq')",
                    new MapSqlParameterSource(), Long.class);
            String number = String.format(java.util.Locale.ROOT, "STU-%d-%04d", year, next);
            if (findByRegistrationNumber(number).isEmpty()) {
                return number;
            }
        }
    }

    @Override
    public void insertBatch(List<Student> students) {
        if (students.isEmpty()) {
            return;
        }
        SqlParameterSource[] batch = students.stream().map(this::paramsFor).toArray(SqlParameterSource[]::new);
        jdbc.batchUpdate(INSERT_BATCH_SQL, batch);
    }

    @Override
    public List<Student> matchImport(List<String> registrations, List<String> emails) {
        return jdbc.query("SELECT " + SELECT_COLUMNS + FROM_JOIN
                + " WHERE s.registration_number IN (:regs) OR lower(s.email) IN (:emails)",
                new MapSqlParameterSource("regs", registrations).addValue("emails",emails), STUDENT_ROW_MAPPER);
    }

    @Override
    public void updateBatch(List<Student> students) {
        SqlParameterSource[] batch = students.stream().map(s -> paramsFor(s).addValue("id",s.getId()))
                .toArray(SqlParameterSource[]::new);
        for (int count : jdbc.batchUpdate(UPDATE_SQL,batch)) {
            if (count != 1) throw new org.springframework.dao.OptimisticLockingFailureException("Student changed");
        }
    }

    @Override
    public Optional<Student> findById(long id) {
        List<Student> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + FROM_JOIN + " WHERE s.id = :id",
                new MapSqlParameterSource("id", id),
                STUDENT_ROW_MAPPER);
        return rows.stream().findFirst();
    }

    @Override
    public Optional<Student> findByRegistrationNumber(String registrationNumber) {
        List<Student> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + FROM_JOIN + " WHERE s.registration_number = :registrationNumber",
                new MapSqlParameterSource("registrationNumber", registrationNumber),
                STUDENT_ROW_MAPPER);
        return rows.stream().findFirst();
    }

    @Override
    public Optional<Student> findByEmail(String email) {
        // Case-insensitive lookup backed by the unique functional index on LOWER(email).
        List<Student> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + FROM_JOIN + " WHERE LOWER(s.email) = LOWER(:email)",
                new MapSqlParameterSource("email", email),
                STUDENT_ROW_MAPPER);
        return rows.stream().findFirst();
    }

    @Override
    public int update(Student student) {
        MapSqlParameterSource params = paramsFor(student).addValue("id", student.getId());
        return jdbc.update(UPDATE_SQL, params);
    }

    @Override
    public int deleteById(long id) {
        return jdbc.update("DELETE FROM students WHERE id = :id", new MapSqlParameterSource("id", id));
    }

    @Override
    public int updateStatus(long id, StudentStatus status) {
        return jdbc.update("UPDATE students SET status = :status, updated_at = now() WHERE id = :id",
                new MapSqlParameterSource("id", id).addValue("status", status.name()));
    }

    @Override
    public int updateContactDetails(long id, String phone, String addressLine1,
                                    String city, String state, String postalCode) {
        return jdbc.update("""
                UPDATE students SET
                    phone         = :phone,
                    address_line1 = :addressLine1,
                    city          = :city,
                    state         = :state,
                    postal_code   = :postalCode,
                    updated_at    = now()
                WHERE id = :id
                """, new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("phone", phone)
                .addValue("addressLine1", addressLine1)
                .addValue("city", city)
                .addValue("state", state)
                .addValue("postalCode", postalCode));
    }

    @Override
    public PageResult<Student> search(StudentFilter filter) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        QueryParts parts = buildQuery(filter, params);
        params.addValue("limit", filter.getSize());
        params.addValue("offset", filter.offset());

        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOIN + parts.whereClause() + orderBy(filter)
                + " LIMIT :limit OFFSET :offset";
        List<Student> rows = jdbc.query(sql, params, STUDENT_ROW_MAPPER);
        long total = count(filter);
        return PageResult.of(rows, filter.getPage(), filter.getSize(), total, filter.getSort(), filter.getDirection());
    }

    @Override
    public long count(StudentFilter filter) {
        QueryParts parts = buildQuery(filter, new MapSqlParameterSource());
        Long total = jdbc.queryForObject(
                "SELECT COUNT(*) " + FROM_JOIN + parts.whereClause(), parts.params(), Long.class);
        return total == null ? 0 : total;
    }

    @Override
    public java.util.stream.Stream<Student> streamForExport(StudentFilter filter, int maxRows) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        QueryParts parts = buildQuery(filter, params);
        params.addValue("limit", maxRows);
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOIN + parts.whereClause() + orderBy(filter) + " LIMIT :limit";
        return jdbc.queryForStream(sql, params, STUDENT_ROW_MAPPER);
    }

    @Override
    public List<Student> findRecentlyAdded(int limit) {
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOIN
                + " ORDER BY s.created_at DESC, s.id DESC LIMIT :limit";
        return jdbc.query(sql, new MapSqlParameterSource("limit", limit), STUDENT_ROW_MAPPER);
    }

    @Override
    public Set<String> findAcademicYears() {
        List<String> years = jdbc.queryForList(
                "SELECT DISTINCT academic_year FROM students ORDER BY academic_year DESC",
                new MapSqlParameterSource(), String.class);
        return new LinkedHashSet<>(years);
    }

    @Override
    public long countAll() {
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM students", new MapSqlParameterSource(), Long.class);
        return total == null ? 0 : total;
    }

    @Override
    public List<String> explainSearchPlan(StudentFilter filter) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        QueryParts parts = buildQuery(filter, params);
        params.addValue("limit", filter.getSize());
        params.addValue("offset", filter.offset());
        String sql = "EXPLAIN (ANALYZE, BUFFERS) SELECT " + SELECT_COLUMNS + FROM_JOIN + parts.whereClause()
                + orderBy(filter) + " LIMIT :limit OFFSET :offset";
        return jdbc.queryForList(sql, params, String.class);
    }

    private String orderBy(StudentFilter filter) {
        // sortField.sqlColumn() is an enum constant and direction is normalised to asc/desc.
        return " ORDER BY " + filter.getSortField().sqlColumn() + " " + filter.getDirection().toUpperCase(Locale.ROOT)
                + ", s.id ASC";
    }

    private QueryParts buildQuery(StudentFilter filter, MapSqlParameterSource params) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");

        if (filter.getQ() != null) {
            where.append(" AND (s.registration_number ILIKE :qPrefix")
                    .append(" OR s.first_name ILIKE :qContains")
                    .append(" OR s.last_name ILIKE :qContains")
                    .append(" OR s.email ILIKE :qContains)");
            params.addValue("qPrefix", SqlUtils.prefixPattern(filter.getQ()));
            params.addValue("qContains", SqlUtils.containsPattern(filter.getQ()));
        }
        if (filter.getRegistrationNumber() != null) {
            where.append(" AND s.registration_number ILIKE :registrationNumber");
            params.addValue("registrationNumber", SqlUtils.prefixPattern(filter.getRegistrationNumber()));
        }
        if (filter.getFirstName() != null) {
            where.append(" AND s.first_name ILIKE :firstName");
            params.addValue("firstName", SqlUtils.containsPattern(filter.getFirstName()));
        }
        if (filter.getLastName() != null) {
            where.append(" AND s.last_name ILIKE :lastName");
            params.addValue("lastName", SqlUtils.containsPattern(filter.getLastName()));
        }
        if (filter.getEmail() != null) {
            where.append(" AND s.email ILIKE :email");
            params.addValue("email", SqlUtils.containsPattern(filter.getEmail()));
        }
        if (filter.getDepartmentId() != null) {
            where.append(" AND p.department_id = :departmentId");
            params.addValue("departmentId", filter.getDepartmentId());
        }
        if (filter.getProgramId() != null) {
            where.append(" AND s.program_id = :programId");
            params.addValue("programId", filter.getProgramId());
        }
        if (filter.getAcademicYear() != null) {
            where.append(" AND s.academic_year = :academicYear");
            params.addValue("academicYear", filter.getAcademicYear());
        }
        if (filter.getSemester() != null) {
            where.append(" AND s.semester = :semester");
            params.addValue("semester", filter.getSemester());
        }
        if (filter.getStatus() != null) {
            where.append(" AND s.status = :status");
            params.addValue("status", filter.getStatus());
        }
        return new QueryParts(where.toString(), params);
    }

    private MapSqlParameterSource paramsFor(Student student) {
        return new MapSqlParameterSource()
                .addValue("registrationNumber", student.getRegistrationNumber())
                .addValue("firstName", student.getFirstName())
                .addValue("lastName", student.getLastName())
                .addValue("email", student.getEmail())
                .addValue("phone", student.getPhone())
                .addValue("dateOfBirth", student.getDateOfBirth())
                .addValue("programId", student.getProgramId())
                .addValue("academicYear", student.getAcademicYear())
                .addValue("semester", student.getSemester())
                .addValue("admissionDate", student.getAdmissionDate())
                .addValue("status", student.getStatus() == null ? null : student.getStatus().name())
                .addValue("addressLine1", student.getAddressLine1())
                .addValue("city", student.getCity())
                .addValue("state", student.getState())
                .addValue("postalCode", student.getPostalCode());
    }

    private record QueryParts(String whereClause, MapSqlParameterSource params) {
    }
}
