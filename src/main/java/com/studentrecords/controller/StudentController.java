package com.studentrecords.controller;

import com.studentrecords.dto.PageResult;
import com.studentrecords.dto.StudentFilter;
import com.studentrecords.dto.StudentForm;
import com.studentrecords.exception.ApplicationException;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.model.Program;
import com.studentrecords.model.Student;
import com.studentrecords.model.StudentStatus;
import com.studentrecords.service.CsvExportService;
import com.studentrecords.service.PdfExportService;
import com.studentrecords.service.QuizService;
import com.studentrecords.service.AcademicService;
import com.studentrecords.service.AttendanceService;
import com.studentrecords.service.ReferenceDataService;
import com.studentrecords.service.StudentService;
import com.studentrecords.service.StudentImportService;
import com.studentrecords.util.PageLinks;
import com.studentrecords.util.TableSorter;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Student management endpoints: list/search, create, edit, view, delete and CSV export. */
@Controller
@RequestMapping("/students")
public class StudentController {

    private static final Logger log = LoggerFactory.getLogger(StudentController.class);
    private static final List<Integer> PAGE_SIZES = List.of(10, 20, 50, 100);
    private static final List<Integer> SEMESTERS = List.of(1, 2, 3, 4, 5, 6, 7, 8);

    private final StudentService studentService;
    private final ReferenceDataService referenceDataService;
    private final CsvExportService csvExportService;
    private final QuizService quizService;
    private final PdfExportService pdfExportService;

    private final AttendanceService attendance;

    private final AcademicService academic;
    private final StudentImportService imports;

    public StudentController(StudentService studentService,
                             ReferenceDataService referenceDataService,
                             CsvExportService csvExportService,
                             QuizService quizService,
                             PdfExportService pdfExportService, AttendanceService attendance, AcademicService academic, StudentImportService imports) {
        this.imports = imports;
        this.academic = academic;
        this.attendance = attendance;
        this.studentService = studentService;
        this.referenceDataService = referenceDataService;
        this.csvExportService = csvExportService;
        this.quizService = quizService;
        this.pdfExportService = pdfExportService;
    }

    /** Trims every submitted string and turns blank values into null before validation. */
    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @GetMapping
    public String list(@ModelAttribute("filter") StudentFilter filter, Model model) {
        model.addAttribute("maxMb", imports.maxMb());
        model.addAttribute("maxRows", imports.maxRows());
        PageResult<Student> page = studentService.search(filter);
        model.addAttribute("page", page);
        model.addAttribute("sorter", new TableSorter(filter.toQueryParams(), filter.getSort(), filter.getDirection()));
        model.addAttribute("links", new PageLinks(filter.toQueryParams(), page));
        model.addAttribute("departments", referenceDataService.departments());
        model.addAttribute("programs", referenceDataService.activePrograms());
        model.addAttribute("statuses", StudentStatus.values());
        model.addAttribute("semesters", SEMESTERS);
        model.addAttribute("academicYears", academicYearOptions());
        model.addAttribute("pageSizes", PAGE_SIZES);
        model.addAttribute("activeFilterCount", countActiveFilters(filter));
        return "students/list";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        StudentForm form = new StudentForm();
        form.setStatus(StudentStatus.ACTIVE.name());
        form.setSemester(1);
        form.setAcademicYear(currentAcademicYear());
        form.setAdmissionDate(LocalDate.now());
        model.addAttribute("form", form);
        model.addAttribute("mode", "create");
        model.addAttribute("formAction", "/students");
        model.addAttribute("cancelUrl", "/students");
        prepareFormModel(model);
        return "students/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") StudentForm form,
                         BindingResult bindingResult,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("mode", "create");
            model.addAttribute("formAction", "/students");
            model.addAttribute("cancelUrl", "/students");
            prepareFormModel(model);
            return "students/form";
        }
        try {
            long id = studentService.create(form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Student " + form.getFirstName() + " " + form.getLastName() + " was added successfully.");
            return "redirect:/students/" + id;
        } catch (BusinessValidationException ex) {
            bindingResult.rejectValue(ex.getField(), "business", ex.getMessage());
            model.addAttribute("mode", "create");
            model.addAttribute("formAction", "/students");
            model.addAttribute("cancelUrl", "/students");
            prepareFormModel(model);
            return "students/form";
        }
    }

    @GetMapping("/{id}")
    public String view(@PathVariable long id, Model model) {
        model.addAttribute("student", studentService.requireStudent(id));
        model.addAttribute("att", attendance.overall(id));
        model.addAttribute("recentDays", attendance.history(id,null,"",5,0));
        model.addAttribute("corrections", academic.history(id));
        model.addAttribute("performance", quizService.teacherPerformance(id));
        return "students/view";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable long id, Model model) {
        Student student = studentService.requireStudent(id);
        model.addAttribute("form", new StudentForm(student));
        model.addAttribute("student", student);
        model.addAttribute("mode", "edit");
        model.addAttribute("formAction", "/students/" + id);
        model.addAttribute("cancelUrl", "/students/" + id);
        prepareFormModel(model);
        return "students/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable long id,
                         @Valid @ModelAttribute("form") StudentForm form,
                         BindingResult bindingResult,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        Student student = studentService.requireStudent(id);
        model.addAttribute("student", student);
        if (bindingResult.hasErrors()) {
            model.addAttribute("mode", "edit");
            model.addAttribute("formAction", "/students/" + id);
            model.addAttribute("cancelUrl", "/students/" + id);
            prepareFormModel(model);
            return "students/form";
        }
        try {
            studentService.update(id, form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Student " + form.getFirstName() + " " + form.getLastName() + " was updated successfully.");
            return "redirect:/students/" + id;
        } catch (BusinessValidationException ex) {
            bindingResult.rejectValue(ex.getField(), "business", ex.getMessage());
            model.addAttribute("mode", "edit");
            model.addAttribute("formAction", "/students/" + id);
            model.addAttribute("cancelUrl", "/students/" + id);
            prepareFormModel(model);
            return "students/form";
        }
    }

    @PostMapping("/{id}/status")
    public String updateStatus(@PathVariable long id,
                               @RequestParam String status,
                               RedirectAttributes redirectAttributes) {
        try {
            StudentStatus next = StudentStatus.fromValue(status);
            studentService.setStatus(id, next);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Student status changed to " + next.getLabel() + ".");
            return "redirect:/students/" + id;
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", "Choose a valid student status.");
            return "redirect:/students/" + id;
        }
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable long id, RedirectAttributes redirectAttributes) {
        Student student = studentService.requireStudent(id);
        try {
            studentService.delete(id);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Student " + student.getRegistrationNumber() + " was deleted.");
            return "redirect:/students";
        } catch (ApplicationException ex) {
            log.warn("Delete rejected for student id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/students/" + id;
        }
    }

    @GetMapping("/export.csv")
    public void exportCsv(@ModelAttribute("filter") StudentFilter filter, HttpServletResponse response) throws IOException {
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"students-" + LocalDate.now() + ".csv\"");
        try (Writer writer = new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8)) {
            writer.write('\uFEFF'); // BOM keeps Excel happy with UTF-8
            int rows = csvExportService.export(filter, writer);
            log.info("Exported {} student rows to CSV", rows);
        }
    }

    @GetMapping("/export.pdf")
    public void exportPdf(@ModelAttribute("filter") StudentFilter filter, HttpServletResponse response)
            throws IOException {
        response.setContentType("application/pdf");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"students-" + LocalDate.now() + ".pdf\"");
        pdfExportService.exportStudents(filter, response.getOutputStream());
    }

    private void prepareFormModel(Model model) {
        model.addAttribute("departments", referenceDataService.departments());
        model.addAttribute("programs", referenceDataService.activePrograms());
        model.addAttribute("statuses", StudentStatus.values());
        model.addAttribute("semesters", SEMESTERS);
        model.addAttribute("academicYears", academicYearOptions());
    }

    /** Academic years in use plus the current one, newest first. */
    private Set<String> academicYearOptions() {
        Set<String> years = new TreeSet<>((a, b) -> b.compareTo(a));
        years.add(currentAcademicYear());
        years.addAll(studentService.academicYears());
        return years;
    }

    private static String currentAcademicYear() {
        LocalDate today = LocalDate.now();
        int start = today.getMonthValue() >= 8 ? today.getYear() : today.getYear() - 1;
        return start + "-" + (start + 1);
    }

    private static int countActiveFilters(StudentFilter filter) {
        int count = 0;
        if (filter.getQ() != null) count++;
        if (filter.getRegistrationNumber() != null) count++;
        if (filter.getFirstName() != null) count++;
        if (filter.getLastName() != null) count++;
        if (filter.getEmail() != null) count++;
        if (filter.getDepartmentId() != null) count++;
        if (filter.getProgramId() != null) count++;
        if (filter.getAcademicYear() != null) count++;
        if (filter.getSemester() != null) count++;
        if (filter.getStatus() != null) count++;
        return count;
    }

    /** Exposes the course list to templates that render the degree/course cascade. */
    @ModelAttribute("programList")
    public List<Program> programList() {
        return referenceDataService.activePrograms();
    }
}
