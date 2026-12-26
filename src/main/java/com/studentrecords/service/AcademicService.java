package com.studentrecords.service;

import com.studentrecords.dao.*;
import com.studentrecords.dto.AcademicCorrection;
import com.studentrecords.model.Program;
import com.studentrecords.exception.BusinessValidationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class AcademicService {
    private final AcademicDao academic;
    private final UserDao users;
    private final ProgramDao programs;
    private final StudentService students;

    public AcademicService(AcademicDao academic, UserDao users, ProgramDao programs, StudentService students) {
        this.academic = academic;
        this.users = users;
        this.programs = programs;
        this.students = students;
    }

    public List<Program> options(long degree) {
        return programs.findActive().stream().filter(p -> p.getDepartmentId() == degree).toList();
    }

    public List<Map<String,Object>> history(long id) { return academic.history(id); }

    @Transactional
    public boolean correct(String email, AcademicCorrection form) {
        var user = users.findByEmail(email).filter(u -> "ROLE_STUDENT".equals(u.getRole()) && u.getStudentId()!=null)
                .orElseThrow(() -> new BusinessValidationException("account","A linked student login is required."));
        academic.lock(user.getStudentId());
        var s = students.requireStudent(user.getStudentId());
        var course = options(s.getDepartmentId()).stream().filter(p -> p.getId().equals(form.programId()))
                .findFirst().orElseThrow(() -> new BusinessValidationException("programId","Choose a course in your degree."));
        if (form.semester() == null || form.semester()<1 || form.semester()>course.getSemesterLimit()
                || (form.reason()!=null && form.reason().length()>200)) {
            throw new BusinessValidationException("semester","Check the semester and use at most 200 characters for the reason.");
        }
        if (s.getProgramId().equals(course.getId()) && s.getSemester().equals(form.semester())) return false;
        academic.correct(s,course,form,user.getId());
        return true;
    }
}
