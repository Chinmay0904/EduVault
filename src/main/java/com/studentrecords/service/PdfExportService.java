package com.studentrecords.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.studentrecords.config.AppProperties;
import com.studentrecords.dao.StudentDao;
import com.studentrecords.dto.StudentFilter;
import com.studentrecords.model.ClassSummary;
import com.studentrecords.model.Quiz;
import com.studentrecords.model.QuizAttempt;
import com.studentrecords.model.QuizStat;
import com.studentrecords.model.Student;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.OutputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Generates simple, printable PDF reports without exposing them through a third party. */
@Service
public class PdfExportService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");
    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(17, 94, 75));
    private static final Font SUBTITLE = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.GRAY);
    private static final Font HEADER = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
    private static final Font CELL = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.DARK_GRAY);

    private final StudentDao studentDao;
    private final AppProperties properties;

    public PdfExportService(StudentDao studentDao, AppProperties properties) {
        this.studentDao = studentDao;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public void exportStudents(StudentFilter filter, OutputStream out) {
        filter.normalize();
        int limit = properties.getExport().getMaxRows();
        Document document = new Document(PageSize.A4.rotate(), 28, 28, 28, 28);
        try (var rows = studentDao.streamForExport(filter, limit)) {
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(new ReportFooter());
            document.open();
            addHeading(document, "Student directory", "Filtered records · Up to " + limit + " students");
            PdfPTable table = studentTable();
            var iterator = rows.iterator();
            int count = 0;
            while (iterator.hasNext()) {
                Student student = iterator.next();
                row(table,
                        student.getRegistrationNumber(),
                        student.getFullName(),
                        student.getEmail(),
                        student.getDepartmentName(),
                        student.getProgramName(),
                        student.getAcademicYear() + " / " + student.getSemester(),
                        student.getAdmissionDate() == null ? "" : student.getAdmissionDate().toString(),
                        student.getStatus() == null ? "" : student.getStatus().getLabel());
                if (++count % 256 == 0 && iterator.hasNext()) {
                    // Start a fresh table so a batch boundary cannot suppress a page header.
                    document.add(table);
                    document.newPage();
                    table = studentTable();
                }
            }
            document.add(table);
            document.add(new Paragraph(count + " record(s)", SUBTITLE));
            document.close();
        } catch (DocumentException ex) {
            throw new IllegalStateException("Could not generate student PDF", ex);
        }
    }

    public void exportQuizResults(Quiz quiz, List<QuizAttempt> attempts, OutputStream out) {
        Document document = new Document(PageSize.A4.rotate(), 28, 28, 28, 28);
        try {
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(new ReportFooter());
            document.open();
            addHeading(document, "Quiz results — " + quiz.getTitle(),
                    quiz.getTotalMarks() + " marks · pass " + quiz.getPassingScore()
                            + " · " + quiz.getDurationMinutes() + " minutes");
            PdfPTable table = table(8);
            header(table, "Registration", "Student", "Email", "Started", "Submitted", "Score", "Percentage", "Result");
            for (QuizAttempt attempt : attempts) {
                row(table,
                        attempt.getRegistrationNumber(),
                        attempt.getStudentName(),
                        attempt.getStudentEmail(),
                        attempt.getStartedAt() == null ? "" : DATE_TIME.format(attempt.getStartedAt()),
                        attempt.getSubmittedAt() == null ? "In progress" : DATE_TIME.format(attempt.getSubmittedAt()),
                        attempt.getScore() == null ? "" : attempt.getScore() + "/" + attempt.getMaxScore(),
                        attempt.isSubmitted() ? attempt.getPercentage() + "%" : "",
                        attempt.isSubmitted() ? attempt.getStatusLabel() : "In progress");
            }
            document.add(table);
            document.close();
        } catch (DocumentException ex) {
            throw new IllegalStateException("Could not generate quiz PDF", ex);
        }
    }

    public void exportAnalytics(ClassSummary summary, List<QuizStat> stats, OutputStream out) {
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        try {
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(new ReportFooter());
            document.open();
            addHeading(document, "Class performance", "Quiz analytics across all published assessments");
            Paragraph overall = new Paragraph("Published quizzes: " + summary.getPublishedQuizzes()
                    + "   ·   Submitted attempts: " + summary.getTotalAttempts()
                    + "   ·   Average: " + summary.getAveragePercent() + "%"
                    + "   ·   Pass rate: " + summary.getPassRate() + "%", CELL);
            overall.setSpacingAfter(12);
            document.add(overall);

            PdfPTable table = table(5);
            header(table, "Quiz", "Status", "Attempts", "Average", "Pass rate");
            for (QuizStat stat : stats) {
                row(table, stat.getTitle(), stat.getStatusLabel(), String.valueOf(stat.getAttempts()),
                        stat.getAveragePercent() + "%", stat.getPassRate() + "%");
            }
            document.add(table);
            document.close();
        } catch (DocumentException ex) {
            throw new IllegalStateException("Could not generate analytics PDF", ex);
        }
    }

    private static final class ReportFooter extends com.lowagie.text.pdf.PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            com.lowagie.text.pdf.ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_RIGHT,
                    new com.lowagie.text.Phrase("EduVault   /   " + java.time.LocalDate.now()
                            + "   /   Page " + writer.getPageNumber(), SUBTITLE),
                    document.right(), 12, 0);
        }
    }

    private static void addHeading(Document document, String title, String subtitle) throws DocumentException {
        Paragraph heading = new Paragraph(title, TITLE);
        heading.setSpacingAfter(2);
        document.add(heading);
        Paragraph sub = new Paragraph(subtitle, SUBTITLE);
        sub.setSpacingAfter(14);
        document.add(sub);
    }

    private static PdfPTable studentTable() {
        PdfPTable table = table(8);
        header(table, "Registration", "Student", "Email", "Degree", "Course", "Year / Sem", "Joined", "Status");
        return table;
    }

    private static PdfPTable table(int columns) {
        PdfPTable table = new PdfPTable(columns);
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        table.setSpacingBefore(8);
        return table;
    }

    private static void header(PdfPTable table, String... labels) {
        for (String label : labels) {
            PdfPCell cell = new PdfPCell(new Phrase(label, HEADER));
            cell.setBackgroundColor(new Color(17, 94, 75));
            cell.setPadding(5);
            cell.setHorizontalAlignment(Element.ALIGN_LEFT);
            table.addCell(cell);
        }
    }

    private static void row(PdfPTable table, String... values) {
        for (String value : values) {
            PdfPCell cell = new PdfPCell(new Phrase(value == null ? "" : value, CELL));
            cell.setPadding(4);
            table.addCell(cell);
        }
    }
}
