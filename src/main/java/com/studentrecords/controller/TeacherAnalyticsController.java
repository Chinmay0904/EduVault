package com.studentrecords.controller;

import com.studentrecords.service.PdfExportService;
import com.studentrecords.service.QuizService;
import com.studentrecords.util.CsvWriter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/** Teacher-only class performance dashboard. */
@Controller
@RequestMapping("/teacher/analytics")
public class TeacherAnalyticsController {

    private final QuizService quizService;
    private final PdfExportService pdfExportService;

    public TeacherAnalyticsController(QuizService quizService, PdfExportService pdfExportService) {
        this.quizService = quizService;
        this.pdfExportService = pdfExportService;
    }

    @GetMapping
    public String index(Model model) {
        model.addAttribute("summary", quizService.classSummary());
        model.addAttribute("quizStats", quizService.quizStats());
        model.addAttribute("recentAttempts", quizService.recentAttempts(20));
        return "teacher/analytics/index";
    }

    @GetMapping("/export.pdf")
    public void exportPdf(HttpServletResponse response) throws IOException {
        response.setContentType("application/pdf");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"class-analytics-" + LocalDate.now() + ".pdf\"");
        pdfExportService.exportAnalytics(quizService.classSummary(), quizService.quizStats(),
                response.getOutputStream());
    }

    @GetMapping("/export.csv")
    public void exportCsv(HttpServletResponse response) throws IOException {
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"class-analytics-" + LocalDate.now() + ".csv\"");
        try (Writer writer = new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8)) {
            writer.write('\uFEFF');
            CsvWriter.writeRow(writer, "Quiz", "Status", "Submitted Attempts", "Average %", "Pass Rate %");
            quizService.quizStats().forEach(stat -> {
                try {
                    CsvWriter.writeRow(writer, stat.getTitle(), stat.getStatusLabel(),
                            String.valueOf(stat.getAttempts()),
                            stat.getAveragePercent() + "%", stat.getPassRate() + "%");
                } catch (IOException ex) {
                    throw new java.io.UncheckedIOException(ex);
                }
            });
            writer.flush();
        } catch (java.io.UncheckedIOException ex) {
            throw ex.getCause();
        }
    }
}
