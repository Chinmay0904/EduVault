package com.studentrecords.dao;

import com.studentrecords.model.Student;
import com.studentrecords.model.Program;
import com.studentrecords.dto.AcademicCorrection;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import java.util.*;

@Repository
public class AcademicDao {
    private final NamedParameterJdbcTemplate jdbc;
    public AcademicDao(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void lock(long id) {
        jdbc.queryForObject("SELECT id FROM students WHERE id=:id FOR UPDATE", Map.of("id",id), Long.class);
    }

    public void correct(Student s, Program program, AcademicCorrection form, long actor) {
        var args = new MapSqlParameterSource("id",s.getId()).addValue("program",program.getId())
                .addValue("before",s.getProgramCode()).addValue("after",program.getProgramCode())
                .addValue("previous",s.getSemester()).addValue("semester",form.semester())
                .addValue("reason",form.reason()).addValue("actor",actor);
        jdbc.update("UPDATE students SET program_id=:program,semester=:semester,updated_at=now() WHERE id=:id",args);
        jdbc.update("""
                INSERT INTO academic_changes(student_id,old_course,new_course,old_semester,new_semester,reason,changed_by)
                VALUES (:id,:before,:after,:previous,:semester,:reason,:actor)
                """,args);
    }

    public List<Map<String,Object>> history(long id) {
        return jdbc.queryForList("""
                SELECT c.*,u.full_name FROM academic_changes c LEFT JOIN app_users u ON u.id=c.changed_by
                WHERE c.student_id=:id ORDER BY c.id DESC LIMIT 25
                """, Map.of("id",id));
    }
}
