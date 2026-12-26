package com.studentrecords.controller;

import com.studentrecords.dao.UserDao;
import com.studentrecords.dto.*;
import com.studentrecords.exception.*;
import com.studentrecords.service.*;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.time.*;
import java.util.*;

@Controller
public class AttendanceController {
    private final AttendanceService service;
    private final AcademicService academic;
    private final StudentService students;
    private final ReferenceDataService catalog;
    private final UserDao users;

    public AttendanceController(AttendanceService service, AcademicService academic, StudentService students,
                                ReferenceDataService catalog, UserDao users) {
        this.service = service;
        this.academic = academic;
        this.students = students;
        this.catalog = catalog;
        this.users = users;
    }

    @GetMapping("/attendance")
    public String mark(@ModelAttribute("f") AttendanceFilter f, Model model) {
        return page(f,false,model);
    }

    @GetMapping("/attendance/summary")
    public String summary(@ModelAttribute("f") AttendanceFilter f, Model model) {
        return page(f,true,model);
    }

    private void validateRange(AttendanceFilter f) {
        if (f.start()!=null && f.end()!=null && f.start().isAfter(f.end())) {
            throw new InvalidFilterException("The start date must not follow the end date.");
        }
    }

    private String page(AttendanceFilter f, boolean summary, Model model) {
        validateRange(f);
        var rows = service.rows(f,summary);
        model.addAttribute("report",summary);
        model.addAttribute("courses",catalog.programs());
        model.addAttribute("today",service.today());
        model.addAttribute("day",f.date()==null ? service.today() : f.date());
        model.addAttribute("rows",rows);
        model.addAttribute("limit",service.limit());
        model.addAttribute("choices",AttendanceService.STATUSES);
        model.addAttribute("total",rows.isEmpty() ? 0 : rows.getFirst().total());
        model.addAttribute("path",summary ? "/attendance/summary" : "/attendance");
        return "attendance/register";
    }

    @PostMapping("/attendance")
    public String save(@ModelAttribute("f") AttendanceFilter f, @Valid @ModelAttribute AttendanceBatch batch,
                       BindingResult errors, Authentication auth, Model model, RedirectAttributes flash) {
        try {
            if (errors.hasErrors()) throw new BusinessValidationException("marks","Check the selections and 200-character remarks limit.");
            flash.addFlashAttribute("successMessage",service.save(f,batch.getMarks(),auth.getName()));
            return "redirect:" + f.url("/attendance",f.page());
        } catch (BusinessValidationException | DataAccessException ex) {
            model.addAttribute("failure",ex instanceof BusinessValidationException ? ex.getMessage()
                    : "Attendance could not be saved. Reload to check for newer changes before retrying.");
            var pending = new HashMap<Long,AttendanceBatch.Mark>();
            if (batch.getMarks()!=null) batch.getMarks().stream().filter(Objects::nonNull)
                    .forEach(m -> pending.put(m.getStudentId(),m));
            model.addAttribute("pending",pending);
            return page(f,false,model);
        }
    }

    @GetMapping("/attendance/export.csv")
    public void export(@ModelAttribute AttendanceFilter f, HttpServletResponse response) throws IOException {
        validateRange(f);
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition","attachment; filename=attendance.csv");
        service.export(f,response.getWriter());
    }

    @PostMapping("/student/academic")
    public String correct(@Valid @ModelAttribute AcademicCorrection form, BindingResult errors,
                          Authentication auth, RedirectAttributes flash) {
        try {
            if (errors.hasErrors()) throw new BusinessValidationException("course","Check the course, semester and reason.");
            flash.addFlashAttribute("successMessage",academic.correct(auth.getName(),form)
                    ? "Course and semester saved." : "Your academic record is unchanged.");
        } catch (BusinessValidationException ex) {
            flash.addFlashAttribute("errorMessage",ex.getMessage());
        }
        return "redirect:/profile";
    }

    @GetMapping({"/student/attendance","/attendance/history/{studentId}"})
    public String history(@PathVariable(required=false) Long studentId, Authentication auth,
                          @RequestParam(defaultValue="") String month, @RequestParam(defaultValue="") String status,
                          @RequestParam(defaultValue="1") int page, @RequestParam(defaultValue="1") int auditPage,
                          Model model) {
        boolean teacher = studentId!=null;
        long id = teacher ? studentId : users.findByEmail(auth.getName()).map(u -> u.getStudentId())
                .orElseThrow(() -> new StudentNotFoundException(-1));
        YearMonth selected;
        try {
            selected = month.isBlank() ? null : YearMonth.parse(month);
        } catch (DateTimeException ex) {
            throw new InvalidFilterException("Select a valid month.");
        }
        page = Math.max(1,page);
        auditPage = Math.max(1,auditPage);
        model.addAttribute("teacher",teacher);
        model.addAttribute("student",students.requireStudent(id));
        model.addAttribute("att",service.overall(id));
        model.addAttribute("path",teacher ? "/attendance/history/"+id : "/student/attendance");
        model.addAttribute("month",month);
        model.addAttribute("status",status);
        model.addAttribute("choices",AttendanceService.STATUSES);
        model.addAttribute("page",page);
        model.addAttribute("days",service.history(id,selected,status,20,(page-1L)*20));
        if (teacher) {
            model.addAttribute("auditPage",auditPage);
            model.addAttribute("changes",service.changes(id,(auditPage-1L)*20));
        }
        return "attendance/history";
    }
}
