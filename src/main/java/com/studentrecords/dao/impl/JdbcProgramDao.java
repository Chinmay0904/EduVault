package com.studentrecords.dao.impl;

import com.studentrecords.dao.ProgramDao;
import com.studentrecords.model.Program;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JdbcProgramDao implements ProgramDao {

    private static final String SELECT = """
            SELECT p.id, p.department_id, d.department_name, p.program_code, p.program_name,
                   p.duration_years, p.active
            FROM programs p
            JOIN departments d ON d.id = p.department_id
            """;

    private static final RowMapper<Program> ROW_MAPPER = (rs, rowNum) -> {
        Program program = new Program();
        program.setId(rs.getLong("id"));
        program.setDepartmentId(rs.getLong("department_id"));
        program.setDepartmentName(rs.getString("department_name"));
        program.setProgramCode(rs.getString("program_code"));
        program.setProgramName(rs.getString("program_name"));
        program.setDurationYears(rs.getInt("duration_years"));
        program.setActive(rs.getBoolean("active"));
        return program;
    };

    private final JdbcTemplate jdbc;

    public JdbcProgramDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Program> findAll() {
        return jdbc.query(SELECT + " ORDER BY d.department_name, p.program_name", ROW_MAPPER);
    }

    @Override
    public List<Program> findActive() {
        return jdbc.query(SELECT + " WHERE p.active ORDER BY d.department_name, p.program_name", ROW_MAPPER);
    }

    @Override
    public Optional<Program> findById(long id) {
        return jdbc.query(SELECT + " WHERE p.id = ?", ROW_MAPPER, id).stream().findFirst();
    }

    @Override
    public Optional<Program> findByCode(String programCode) {
        return jdbc.query(SELECT + " WHERE p.program_code = ?", ROW_MAPPER, programCode)
                .stream().findFirst();
    }

    @Override
    public long countAll() {
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM programs", Long.class);
        return total == null ? 0 : total;
    }
}
