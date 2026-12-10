package com.studentrecords.dao.impl;

import com.studentrecords.dao.DepartmentDao;
import com.studentrecords.model.Department;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JdbcDepartmentDao implements DepartmentDao {

    private static final RowMapper<Department> ROW_MAPPER = (rs, rowNum) -> new Department(
            rs.getLong("id"),
            rs.getString("department_code"),
            rs.getString("department_name"));

    private final JdbcTemplate jdbc;

    public JdbcDepartmentDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Department> findAll() {
        return jdbc.query("""
                SELECT id, department_code, department_name
                FROM departments
                ORDER BY department_name
                """, ROW_MAPPER);
    }

    @Override
    public Optional<Department> findById(long id) {
        return jdbc.query("""
                        SELECT id, department_code, department_name
                        FROM departments
                        WHERE id = ?
                        """, ROW_MAPPER, id)
                .stream().findFirst();
    }

    @Override
    public long countAll() {
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM departments", Long.class);
        return total == null ? 0 : total;
    }
}
