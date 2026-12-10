package com.studentrecords.dao.impl;

import com.studentrecords.dao.UserDao;
import com.studentrecords.model.AppUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcUserDao implements UserDao {

    private static final RowMapper<AppUser> ROW_MAPPER = (rs, rowNum) -> {
        AppUser user = new AppUser();
        user.setId(rs.getLong("id"));
        user.setEmail(rs.getString("email"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setFullName(rs.getString("full_name"));
        user.setRole(rs.getString("role"));
        user.setStudentId(rs.getObject("student_id", Long.class));
        user.setEnabled(rs.getBoolean("enabled"));
        Timestamp createdAt = rs.getTimestamp("created_at");
        user.setCreatedAt(createdAt == null ? null : createdAt.toInstant());
        return user;
    };

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;

    public JdbcUserDao(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
    }

    @Override
    public Optional<AppUser> findByEmail(String email) {
        List<AppUser> rows = jdbc.query("""
                SELECT id, email, password_hash, full_name, role, student_id, enabled, created_at
                FROM app_users
                WHERE LOWER(email) = LOWER(?)
                """, ROW_MAPPER, email);
        return rows.stream().findFirst();
    }

    @Override
    public boolean existsByEmail(String email) {
        Boolean exists = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM app_users WHERE LOWER(email) = LOWER(?))",
                Boolean.class, email);
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public Optional<AppUser> findByStudentId(long studentId) {
        List<AppUser> rows = jdbc.query("""
                SELECT id, email, password_hash, full_name, role, student_id, enabled, created_at
                FROM app_users
                WHERE student_id = ?
                """, ROW_MAPPER, studentId);
        return rows.stream().findFirst();
    }

    @Override
    public long count() {
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM app_users", Long.class);
        return total == null ? 0 : total;
    }

    @Override
    public int setEnabledByStudentId(long studentId, boolean enabled) {
        return jdbc.update("UPDATE app_users SET enabled = ? WHERE student_id = ?", enabled, studentId);
    }

    @Override
    public long insert(AppUser user) {
        Long id = namedJdbc.queryForObject("""
                INSERT INTO app_users (email, password_hash, full_name, role, student_id, enabled, created_at)
                VALUES (:email, :passwordHash, :fullName, :role, :studentId, :enabled, now())
                RETURNING id
                """, new MapSqlParameterSource()
                .addValue("email", user.getEmail())
                .addValue("passwordHash", user.getPasswordHash())
                .addValue("fullName", user.getFullName())
                .addValue("role", user.getRole())
                .addValue("studentId", user.getStudentId())
                .addValue("enabled", user.isEnabled()), Long.class);
        if (id == null) {
            throw new IllegalStateException("Insert did not return a generated id");
        }
        user.setId(id);
        return id;
    }
}
