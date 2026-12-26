package com.studentrecords.controller;

import com.studentrecords.dto.ImportPreview;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.service.*;
import com.studentrecords.util.CsvWriter;
import jakarta.servlet.http.*;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.io.IOException;
import java.util.UUID;

@Controller
@RequestMapping("/students/import")
public class ImportController {
    private static final String KEY = ImportController.class.getName();
    private record Pending(byte[] data, ImportPreview preview, boolean done) {}
    private final StudentImportService service;
    private final ReferenceDataService catalog;

    public ImportController(StudentImportService service, ReferenceDataService catalog) {
        this.service = service;
        this.catalog = catalog;
    }

    @GetMapping("/template.csv")
    public void template(HttpServletResponse response) throws IOException {
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition","attachment; filename=student-template.csv");
        var writer = response.getWriter();
        CsvWriter.writeRow(writer,CsvExportService.HEADERS);
        var programs = catalog.activePrograms();
        if (!programs.isEmpty()) {
            var p = programs.getFirst();
            CsvWriter.writeRow(writer,"EX-2025-001","Lea","Silva","lea.silva@example.edu","9876543210","2005-05-12",
                    p.getDepartmentName(),p.getProgramCode(),"2025-2026","1","2025-08-01","ACTIVE",
                    "42 Garden Lane, Unit 2","Pune","Maharashtra","411001","","");
        }
    }

    @PostMapping
    public String validate(@RequestParam MultipartFile file, @RequestParam(defaultValue="false") boolean update,
                           HttpSession session, RedirectAttributes flash) throws IOException {
        try {
            service.checkFile(file.getOriginalFilename(),file.getSize());
            var bytes = file.getBytes();
            var preview = service.preview(bytes,update);
            session.setAttribute(KEY,new Pending(bytes,preview,false));
            return "redirect:/students/import";
        } catch (BusinessValidationException ex) {
            flash.addFlashAttribute("errorMessage",ex.getMessage());
            return "redirect:/students";
        }
    }

    @GetMapping
    public String preview(HttpSession session, Model model) {
        var pending = (Pending)session.getAttribute(KEY);
        if (pending==null) return "redirect:/students";
        model.addAttribute("preview",pending.preview());
        model.addAttribute("done",pending.done());
        return "students/import";
    }

    @PostMapping("/confirm")
    public String confirm(@RequestParam UUID token, HttpSession session, RedirectAttributes flash) {
        // Consume the preview under the session lock before executing any writes.
        Pending pending;
        synchronized (org.springframework.web.util.WebUtils.getSessionMutex(session)) {
            pending = (Pending)session.getAttribute(KEY);
            if (pending==null || pending.done() || !pending.preview().token().equals(token)) {
                flash.addFlashAttribute("errorMessage","This preview is no longer active.");
                return "redirect:/students";
            }
            session.removeAttribute(KEY);
        }
        try {
            var result = service.confirm(pending.data(),pending.preview());
            session.setAttribute(KEY,new Pending(null,result,true));
            return "redirect:/students/import";
        } catch (BusinessValidationException | DataAccessException ex) {
            flash.addFlashAttribute("errorMessage","No changes saved. Check for changed records and validate the file again.");
            return "redirect:/students";
        }
    }

    @PostMapping("/cancel")
    public String cancel(HttpSession session) {
        session.removeAttribute(KEY);
        return "redirect:/students";
    }

    @GetMapping("/errors.csv")
    public void errors(HttpSession session,HttpServletResponse response) throws IOException {
        var pending = (Pending)session.getAttribute(KEY);
        if (pending==null) { response.sendError(404); return; }
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition","attachment; filename=import-errors.csv");
        var writer = response.getWriter();
        CsvWriter.writeRow(writer,"CSV row","Field","Reason");
        for (var item : pending.preview().rows()) {
            if (item.action()==ImportPreview.Action.INVALID) {
                CsvWriter.writeRow(writer,""+item.number(),item.field(),item.message());
            }
        }
    }
}
