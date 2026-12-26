package com.studentrecords.dao;

import com.studentrecords.dto.AttendanceFilter;
import com.studentrecords.dto.AttendanceBatch.Mark;
import com.studentrecords.model.AttendanceStats;
import com.studentrecords.util.SqlUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.stream.Stream;

@Repository
public class AttendanceDao {
    private final NamedParameterJdbcTemplate jdbc;
    private final int threshold;
    private final String zone;

    public AttendanceDao(NamedParameterJdbcTemplate jdbc, @Value("${app.attendance.threshold}") int threshold,
                         @Value("${app.attendance.zone}") String zone) {
        this.jdbc = jdbc;
        this.threshold = threshold;
        this.zone = zone;
    }

    public record Row(long id, String reg, String name, String course, int semester, String choice,
                      String remarks, int version, AttendanceStats stats, long total) {}

    private static final String COUNTS = """
            count(*) FILTER (WHERE a.status='PRESENT') present,
            count(*) FILTER (WHERE a.status='ABSENT') absent,
            count(*) FILTER (WHERE a.status='LATE') late,
            count(*) FILTER (WHERE a.status='EXCUSED') excused,
            count(DISTINCT a.attendance_date) days
            """;

    private AttendanceStats readStats(ResultSet rs) throws SQLException {
        return new AttendanceStats(rs.getLong("present"), rs.getLong("absent"), rs.getLong("late"),
                rs.getLong("excused"), rs.getLong("days"), threshold);
    }

    public AttendanceStats stats(Long student, Long author, LocalDate date) {
        String sql = "SELECT " + COUNTS + " FROM attendance_records a WHERE true";
        var args = new MapSqlParameterSource();
        if (student != null) { sql += " AND student_id=:student"; args.addValue("student", student); }
        if (author != null) { sql += " AND marked_by=:author"; args.addValue("author", author); }
        if (date != null) { sql += " AND attendance_date=:date"; args.addValue("date", date); }
        return jdbc.queryForObject(sql, args, (rs, i) -> readStats(rs));
    }

    public Stream<Row> rows(AttendanceFilter f, LocalDate day, boolean summary, int limit, long offset) {
        var args = new MapSqlParameterSource("day", day).addValue("limit", limit).addValue("offset", offset);
        String filters = "";
        if (!f.q().isBlank()) {
            filters += " AND (s.first_name || ' ' || s.last_name ILIKE :q OR s.registration_number ILIKE :q OR CAST(s.id AS text)=:id)";
            args.addValue("q", SqlUtils.containsPattern(f.q())).addValue("id", f.q());
        }
        if (!f.status().isBlank()) {
            filters += " AND s.status=:status";
            args.addValue("status", f.status());
        }
        String enrollment = "";
        if (!f.course().isBlank()) {
            enrollment += " AND p.program_code=:course";
            args.addValue("course", f.course());
        }
        if (f.semester() != null) {
            enrollment += " AND s.semester=:semester";
            args.addValue("semester", f.semester());
        }
        String range = "";
        if (f.start() != null) { range += " AND attendance_date>=:start"; args.addValue("start", f.start()); }
        if (f.end() != null) { range += " AND attendance_date<=:end"; args.addValue("end", f.end()); }
        String base = """
                SELECT s.id, s.registration_number, s.first_name || ' ' || s.last_name AS name,
                       p.program_code, s.semester, count(*) OVER() AS total,
                """;
        String from = " FROM students s JOIN programs p ON p.id=s.program_id ";
        String sql;
        if (summary) {
            String snapshot = enrollment.replace("p.program_code","a.course_code").replace("s.semester","a.semester");
            sql = base + COUNTS + from + " LEFT JOIN attendance_records a ON a.student_id=s.id" + range
                    + " WHERE true" + filters + " AND ((a.id IS NULL " + enrollment + ") OR (a.id IS NOT NULL "
                    + snapshot + ")) GROUP BY s.id,p.program_code ";
        } else {
            sql = base + "a.status,a.remarks,a.version" + from
                    + " LEFT JOIN attendance_records a ON a.student_id=s.id AND a.attendance_date=:day"
                    + " WHERE true" + filters + enrollment;
        }
        sql += ("id".equals(f.sort()) ? " ORDER BY s.registration_number" : " ORDER BY name,s.id")
                + " LIMIT :limit OFFSET :offset";
        return jdbc.queryForStream(sql, args, (rs,i) -> new Row(rs.getLong("id"), rs.getString("registration_number"),
                rs.getString("name"), rs.getString("program_code"), rs.getInt("semester"),
                summary ? null : rs.getString("status"), summary ? null : rs.getString("remarks"),
                summary ? 0 : rs.getInt("version"), summary ? readStats(rs) : null, rs.getLong("total")));
    }

    public List<Map<String,Object>> history(long student, YearMonth month, String status, int limit, long offset) {
        String sql = """
                SELECT a.*, count(*) OVER() AS total FROM attendance_records a WHERE student_id=:student
                """;
        var args = new MapSqlParameterSource("student", student).addValue("limit", limit).addValue("offset", offset);
        if (month != null) {
            sql += " AND attendance_date>=:start AND attendance_date<:end";
            args.addValue("start", month.atDay(1)).addValue("end", month.plusMonths(1).atDay(1));
        }
        if (!status.isBlank()) { sql += " AND status=:status"; args.addValue("status",status); }
        return jdbc.queryForList(sql + " ORDER BY attendance_date DESC LIMIT :limit OFFSET :offset", args);
    }

    public List<Map<String,Object>> changes(long student, long offset) {
        return jdbc.queryForList("""
                SELECT c.*, a.attendance_date, u.full_name FROM attendance_changes c
                JOIN attendance_records a ON a.id=c.attendance_id JOIN app_users u ON u.id=c.changed_by
                WHERE a.student_id=:id ORDER BY c.id DESC LIMIT 21 OFFSET :offset
                """, Map.of("id",student,"offset",offset));
    }

    // Only the first correction after the selected day can tell us the preceding enrollment.
    private static final String ADD = """
            INSERT INTO attendance_records(student_id,attendance_date,course_code,semester,snapshot_source,status,remarks,marked_by)
            SELECT s.id,:day,coalesce(h.old_course,p.program_code),coalesce(h.old_semester,s.semester),
                   CASE WHEN h.old_course IS NOT NULL THEN 'CORRECTION'
                        WHEN :day < :today THEN 'ESTIMATED' ELSE 'CURRENT' END,:choice,:remarks,:teacher
            FROM students s JOIN programs p ON p.id=s.program_id
            LEFT JOIN LATERAL (
                SELECT old_course,old_semester FROM academic_changes
                WHERE student_id=s.id AND CAST(changed_at AT TIME ZONE :zone AS date)>:day
                ORDER BY changed_at,id LIMIT 1
            ) h ON true WHERE s.id=:student
            ON CONFLICT (student_id,attendance_date) DO NOTHING
            """;

    private static final String CORRECT = """
            WITH previous AS (
                SELECT * FROM attendance_records WHERE student_id=:student AND attendance_date=:day
                  AND version=:version FOR UPDATE
            ), saved AS (
                UPDATE attendance_records a SET status=:choice, remarks=:remarks, version=a.version+1, updated_at=now()
                FROM previous p WHERE a.id=p.id AND a.version=p.version RETURNING a.id
            )
            INSERT INTO attendance_changes(attendance_id,old_status,new_status,old_remarks,new_remarks,changed_by)
            SELECT p.id,p.status,:choice,p.remarks,:remarks,:teacher FROM previous p JOIN saved USING(id)
            """;

    public void batch(List<Mark> rows, long teacher, LocalDate day, LocalDate today, boolean insert) {
        if (rows.isEmpty()) return;
        var params = rows.stream().sorted(Comparator.comparingLong(Mark::getStudentId))
                .map(m -> new MapSqlParameterSource("student",m.getStudentId()).addValue("day",day)
                        .addValue("today",today).addValue("teacher",teacher).addValue("zone",zone)
                        .addValue("choice",m.getChoice()).addValue("remarks",m.getRemarks()).addValue("version",m.getVersion()))
                .toArray(SqlParameterSource[]::new);
        for (int n : jdbc.batchUpdate(insert ? ADD : CORRECT, params)) {
            if (n != 1) throw new org.springframework.dao.OptimisticLockingFailureException("Attendance changed");
        }
    }

    public void seed(LocalDate today) {
        jdbc.update("""
                WITH roster AS (
                    SELECT s.id, s.semester, p.program_code FROM students s JOIN programs p ON p.id=s.program_id
                    WHERE s.status='ACTIVE' AND s.email LIKE '%@students.example.edu'
                      AND s.registration_number LIKE 'SR-%' AND s.admission_date<=:today - 16
                      AND NOT EXISTS (SELECT 1 FROM app_users u WHERE u.student_id=s.id)
                    ORDER BY s.id LIMIT 30
                )
                INSERT INTO attendance_records(student_id,attendance_date,course_code,semester,snapshot_source,status,marked_by)
                SELECT r.id,:today - d,r.program_code,r.semester,'DEMO',
                       CASE (r.id+d)%10 WHEN 0 THEN 'LATE' WHEN 1 THEN 'EXCUSED'
                         WHEN 2 THEN 'ABSENT' WHEN 3 THEN 'ABSENT' ELSE 'PRESENT' END, u.id
                FROM roster r CROSS JOIN generate_series(1,16) d
                CROSS JOIN (SELECT id FROM app_users WHERE role='ROLE_TEACHER' ORDER BY id LIMIT 1) u
                WHERE extract(isodow FROM :today - d)<=5 AND NOT EXISTS
                   (SELECT 1 FROM attendance_records WHERE snapshot_source='DEMO')
                ON CONFLICT DO NOTHING
                """, Map.of("today",today));
    }
}
