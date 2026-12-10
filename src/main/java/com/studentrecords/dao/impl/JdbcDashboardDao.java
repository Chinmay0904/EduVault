package com.studentrecords.dao.impl;

import com.studentrecords.dao.DashboardDao;
import com.studentrecords.model.DashboardStats;
import com.studentrecords.model.LabeledCount;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class JdbcDashboardDao implements DashboardDao {

    private final JdbcTemplate jdbc;

    public JdbcDashboardDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public DashboardStats loadStats() {
        // A single round trip: every counter is a scalar sub-select over the same snapshot.
        return jdbc.queryForObject("""
                SELECT
                    (SELECT COUNT(*) FROM students)                              AS total_students,
                    (SELECT COUNT(*) FROM students WHERE status = 'ACTIVE')      AS active_students,
                    (SELECT COUNT(*) FROM students WHERE status = 'INACTIVE')    AS inactive_students,
                    (SELECT COUNT(*) FROM students WHERE status = 'GRADUATED')   AS graduated_students,
                    (SELECT COUNT(*) FROM students WHERE status = 'SUSPENDED')   AS suspended_students,
                    (SELECT COUNT(*) FROM departments)                           AS total_departments,
                    (SELECT COUNT(*) FROM programs)                              AS total_programs
                """, (rs, rowNum) -> new DashboardStats(
                rs.getLong("total_students"),
                rs.getLong("active_students"),
                rs.getLong("inactive_students"),
                rs.getLong("graduated_students"),
                rs.getLong("suspended_students"),
                rs.getLong("total_departments"),
                rs.getLong("total_programs")));
    }

    @Override
    public List<LabeledCount> countStudentsByDepartment() {
        return jdbc.query("""
                SELECT d.department_name AS label, COUNT(s.id) AS value
                FROM departments d
                LEFT JOIN programs p ON p.department_id = d.id
                LEFT JOIN students s ON s.program_id = p.id
                GROUP BY d.department_name
                ORDER BY COUNT(s.id) DESC, d.department_name
                """, (rs, rowNum) -> new LabeledCount(rs.getString("label"), rs.getLong("value")));
    }

    @Override
    public List<LabeledCount> countStudentsByStatus() {
        return jdbc.query("""
                SELECT status AS label, COUNT(*) AS value
                FROM students
                GROUP BY status
                """, (rs, rowNum) -> new LabeledCount(rs.getString("label"), rs.getLong("value")));
    }
}
