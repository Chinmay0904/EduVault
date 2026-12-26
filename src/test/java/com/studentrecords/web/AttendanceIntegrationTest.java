package com.studentrecords.web;

import com.studentrecords.dto.*;
import com.studentrecords.dto.AttendanceBatch.Mark;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.service.*;
import com.studentrecords.support.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;

class AttendanceIntegrationTest extends AbstractPostgresTest {
    @Autowired AttendanceService service;
    @Autowired AcademicService academic;
    @Autowired RegistrationService registration;
    @Autowired MockMvc mvc;
    private static final String TEACHER = "admin@test.local";
    private static final String EMAIL = "attendance@example.edu";

    private long register() {
        var f = new RegistrationForm();
        f.setFullName("Elena Patel");
        f.setEmail(EMAIL);
        f.setDateOfBirth(LocalDate.of(2004,1,1));
        f.setPassword(UUID.randomUUID().toString());
        f.setConfirmPassword(f.getPassword());
        return registration.register(f).getStudentId();
    }

    private AttendanceFilter day(LocalDate d) {
        return new AttendanceFilter(d,null,null,null,null,null,null,null,null,null);
    }

    @Test
    void savesBatchPreservesUnmarkedAndRejectsStaleVersions() {
        long one = register();
        long two = studentDao.insert(TestFixtures.student("REG-2","second@example.edu",anyProgram().getId()));
        var filter = day(service.today());
        var original = List.of(new Mark(one,0,"LATE","Bus"),new Mark(two,0,null,""));
        service.save(filter,original,TEACHER);
        assertThat(service.overall(one).display()).isEqualTo("100.0%");
        assertThat(service.overall(two).entries()).isZero();
        assertThatThrownBy(() -> service.save(filter,original,TEACHER)).isInstanceOf(BusinessValidationException.class);
        service.save(filter,List.of(new Mark(one,1,"ABSENT","Corrected"),new Mark(two,0,"EXCUSED","")),TEACHER);
        assertThat(service.overall(one).entries()).isOne();
        assertThat(service.overall(one).below()).isTrue();
        assertThat(service.changes(one,0)).hasSize(1);
        assertThat(service.overall(two).counted()).isZero();
        studentDao.deleteById(one);
        assertThat(service.changes(one,0)).isEmpty();
        assertThat(service.overall(one).entries()).isZero();
    }

    @Test
    void competingSavesCannotBothWin() throws Exception {
        long id = register();
        var f = day(service.today());
        var gate = new java.util.concurrent.CountDownLatch(1);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var results = new ArrayList<java.util.concurrent.Future<Boolean>>();
            for (var status : List.of("PRESENT","EXCUSED")) {
                results.add(pool.submit(() -> {
                    gate.await();
                    try {
                        service.save(f,List.of(new Mark(id,0,status,"")),TEACHER);
                        return true;
                    } catch (BusinessValidationException | org.springframework.dao.OptimisticLockingFailureException conflict) {
                        return false;
                    }
                }));
            }
            gate.countDown();
            assertThat(results.get(0).get()).isNotEqualTo(results.get(1).get());
        }
        assertThat(service.overall(id).entries()).isOne();
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void rejectsCourseOutsideStudentDegree() {
        long id = register();
        Long degree = jdbcTemplate.queryForObject("""
                INSERT INTO departments(department_code,department_name) VALUES ('TEST','Test degree') RETURNING id
                """,Long.class);
        Long course = jdbcTemplate.queryForObject("""
                INSERT INTO programs(department_id,program_code,program_name) VALUES (?,'TEST','Other') RETURNING id
                """,Long.class,degree);
        assertThatThrownBy(() -> academic.correct(EMAIL,new AcademicCorrection(course,1,null)))
                .isInstanceOf(BusinessValidationException.class);
        assertThat(academic.history(id)).isEmpty();
    }

    @Test
    void invalidDateAndStatusesNeverWrite() {
        long id = register();
        assertThatThrownBy(() -> service.save(day(service.today().plusDays(1)),
                List.of(new Mark(id,0,"PRESENT","")),TEACHER)).isInstanceOf(BusinessValidationException.class);
        assertThatThrownBy(() -> service.save(day(service.today()),
                List.of(new Mark(id,0,"UNKNOWN","")),TEACHER)).isInstanceOf(BusinessValidationException.class);
        assertThat(service.overall(id).entries()).isZero();
    }

    @Test
    @WithMockUser(username=EMAIL,roles="STUDENT")
    void changesOnlyOwnEnrollmentWithoutRewritingHistory() throws Exception {
        long id = register();
        var old = students(id);
        service.save(day(service.today()),List.of(new Mark(id,0,"PRESENT","Lab")),TEACHER);
        long course = programDao.findActive().stream().filter(p -> !p.getId().equals(old.getProgramId()))
                .findFirst().orElseThrow().getId();
        long other = studentDao.insert(TestFixtures.student("OTHER-9","other9@example.edu",anyProgram().getId()));
        mvc.perform(post("/student/academic").with(csrf()).param("studentId",""+other).param("status","SUSPENDED")
                .param("programId",""+course).param("semester","4").param("reason","Correction"))
                .andExpect(redirectedUrl("/profile"));
        assertThat(students(id).getProgramId()).isEqualTo(course);
        assertThat(students(id).getSemester()).isEqualTo(4);
        assertThat(students(id).getStatus()).isEqualTo(old.getStatus());
        assertThat(students(other).getSemester()).isEqualTo(3);
        assertThat(academic.correct(EMAIL,new AcademicCorrection(course,4,null))).isFalse();
        assertThat(academic.history(id)).hasSize(1);
        assertThat(service.history(id,null,"",10,0).getFirst().get("course_code")).isEqualTo(old.getProgramCode());
        mvc.perform(get("/student/attendance").param("studentId",""+other)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Lab"))).andExpect(content().string(not(containsString("OTHER-9"))));
        for (String path : List.of("/attendance","/attendance/export.csv","/attendance/history/"+other,"/students/import")) {
            mvc.perform(get(path)).andExpect(redirectedUrl("/student/dashboard"));
        }
        mvc.perform(post("/attendance").with(csrf())).andExpect(redirectedUrl("/student/dashboard"));
    }

    private com.studentrecords.model.Student students(long id) { return studentDao.findById(id).orElseThrow(); }

    @Test
    void invalidCourseAndSemesterAreRejected() {
        long id = register();
        long course = students(id).getProgramId();
        for (var correction : List.of(new AcademicCorrection(course,9,null),new AcademicCorrection(-1L,1,null),
                new AcademicCorrection(course,2,"x".repeat(201)))) {
            assertThatThrownBy(() -> academic.correct(EMAIL,correction)).isInstanceOf(BusinessValidationException.class);
        }
        assertThat(academic.history(id)).isEmpty();
    }

    @Test
    @WithMockUser(username=TEACHER,roles="TEACHER")
    void teacherCanReadSummaryAndExport() throws Exception {
        long id = register();
        service.save(day(service.today()),List.of(new Mark(id,0,"LATE","")),TEACHER);
        for (var path : List.of("/attendance/summary","/attendance/export.csv","/attendance/history/"+id)) {
            mvc.perform(get(path)).andExpect(status().isOk()).andExpect(content().string(containsString("100.0%")));
        }
        mvc.perform(get("/attendance")).andExpect(status().isOk());
    }
}
