package com.studentrecords.controller;

import com.studentrecords.dto.QuestionForm;
import com.studentrecords.dto.QuizForm;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.model.Quiz;
import com.studentrecords.model.QuizAttempt;
import com.studentrecords.model.QuizQuestion;
import com.studentrecords.service.PdfExportService;
import com.studentrecords.service.QuizService;
import com.studentrecords.util.CsvWriter;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.Map;

/** Teacher-only quiz workspace at /teacher/quizzes. */
@Controller
@RequestMapping("/teacher/quizzes")
public class TeacherQuizController {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final QuizService quizService;
    private final PdfExportService pdfExportService;

    public TeacherQuizController(QuizService quizService, PdfExportService pdfExportService) {
        this.quizService = quizService;
        this.pdfExportService = pdfExportService;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("quizzes", quizService.listQuizzes());
        model.addAttribute("summary", quizService.classSummary());
        return "teacher/quizzes/list";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("form", new QuizForm());
        model.addAttribute("mode", "create");
        model.addAttribute("formAction", "/teacher/quizzes");
        model.addAttribute("cancelUrl", "/teacher/quizzes");
        return "teacher/quizzes/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") QuizForm form,
                         BindingResult bindingResult,
                         Authentication authentication,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return formView(model, "create", null);
        }
        try {
            long id = quizService.createQuiz(form, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Quiz created. Add questions next.");
            return "redirect:/teacher/quizzes/" + id;
        } catch (BusinessValidationException ex) {
            bindingResult.rejectValue(ex.getField(), "business", ex.getMessage());
            return formView(model, "create", null);
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable long id, Model model) {
        Quiz quiz = quizService.requireQuiz(id);
        List<QuizQuestion> questions = quizService.questions(id);
        List<QuizAttempt> attempts = quizService.attemptsForQuiz(id);
        int submitted = (int) attempts.stream().filter(QuizAttempt::isSubmitted).count();
        int passed = (int) attempts.stream().filter(a -> Boolean.TRUE.equals(a.getPassed())).count();
        int average = submitted == 0 ? 0 : (int) Math.round(attempts.stream()
                .filter(QuizAttempt::isSubmitted)
                .mapToInt(QuizAttempt::getPercentage)
                .average().orElse(0));

        model.addAttribute("quiz", quiz);
        model.addAttribute("questions", questions);
        model.addAttribute("attempts", attempts);
        model.addAttribute("submittedCount", submitted);
        model.addAttribute("passedCount", passed);
        model.addAttribute("averagePercent", average);
        return "teacher/quizzes/detail";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable long id, Model model) {
        Quiz quiz = quizService.requireQuiz(id);
        model.addAttribute("form", new QuizForm(quiz));
        model.addAttribute("quiz", quiz);
        model.addAttribute("mode", "edit");
        model.addAttribute("formAction", "/teacher/quizzes/" + id);
        model.addAttribute("cancelUrl", "/teacher/quizzes/" + id);
        return "teacher/quizzes/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable long id,
                         @Valid @ModelAttribute("form") QuizForm form,
                         BindingResult bindingResult,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return formView(model, "edit", id);
        }
        try {
            quizService.updateQuiz(id, form);
            redirectAttributes.addFlashAttribute("successMessage", "Quiz settings saved.");
            return "redirect:/teacher/quizzes/" + id;
        } catch (BusinessValidationException ex) {
            bindingResult.rejectValue(ex.getField(), "business", ex.getMessage());
            return formView(model, "edit", id);
        }
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable long id, RedirectAttributes redirectAttributes) {
        quizService.deleteQuiz(id);
        redirectAttributes.addFlashAttribute("successMessage", "Quiz deleted.");
        return "redirect:/teacher/quizzes";
    }

    @PostMapping("/{id}/publish")
    public String publish(@PathVariable long id, RedirectAttributes redirectAttributes) {
        try {
            quizService.publish(id);
            redirectAttributes.addFlashAttribute("successMessage", "Quiz published and open to students.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/teacher/quizzes/" + id;
    }

    @PostMapping("/{id}/close")
    public String close(@PathVariable long id, RedirectAttributes redirectAttributes) {
        quizService.close(id);
        redirectAttributes.addFlashAttribute("successMessage", "Quiz closed. Students can no longer start it.");
        return "redirect:/teacher/quizzes/" + id;
    }

    @PostMapping("/{id}/release")
    public String release(@PathVariable long id, RedirectAttributes redirectAttributes) {
        quizService.setResultsReleased(id, true);
        redirectAttributes.addFlashAttribute("successMessage", "Results released to students.");
        return "redirect:/teacher/quizzes/" + id;
    }

    @PostMapping("/{id}/hide-results")
    public String hideResults(@PathVariable long id, RedirectAttributes redirectAttributes) {
        quizService.setResultsReleased(id, false);
        redirectAttributes.addFlashAttribute("successMessage", "Results hidden from students again.");
        return "redirect:/teacher/quizzes/" + id;
    }

    @GetMapping("/{id}/questions/new")
    public String questionForm(@PathVariable long id, Model model) {
        Quiz quiz = quizService.requireQuiz(id);
        model.addAttribute("quiz", quiz);
        model.addAttribute("form", new QuestionForm());
        model.addAttribute("mode", "create");
        model.addAttribute("formAction", "/teacher/quizzes/" + id + "/questions");
        model.addAttribute("cancelUrl", "/teacher/quizzes/" + id);
        return "teacher/quizzes/question-form";
    }

    @PostMapping("/{id}/questions")
    public String addQuestion(@PathVariable long id,
                              @Valid @ModelAttribute("form") QuestionForm form,
                              BindingResult bindingResult,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("quiz", quizService.requireQuiz(id));
            model.addAttribute("mode", "create");
            model.addAttribute("formAction", "/teacher/quizzes/" + id + "/questions");
            model.addAttribute("cancelUrl", "/teacher/quizzes/" + id);
            return "teacher/quizzes/question-form";
        }
        try {
            quizService.addQuestion(id, form);
            redirectAttributes.addFlashAttribute("successMessage", "Question added.");
            return "redirect:/teacher/quizzes/" + id;
        } catch (BusinessValidationException ex) {
            bindingResult.reject("business", ex.getMessage());
            model.addAttribute("quiz", quizService.requireQuiz(id));
            model.addAttribute("mode", "create");
            model.addAttribute("formAction", "/teacher/quizzes/" + id + "/questions");
            model.addAttribute("cancelUrl", "/teacher/quizzes/" + id);
            return "teacher/quizzes/question-form";
        }
    }

    @GetMapping("/{id}/questions/{questionId}/edit")
    public String editQuestion(@PathVariable long id, @PathVariable long questionId, Model model) {
        QuizQuestion question = quizService.requireQuestion(id, questionId);
        model.addAttribute("quiz", quizService.requireQuiz(id));
        model.addAttribute("form", new QuestionForm(question));
        model.addAttribute("mode", "edit");
        model.addAttribute("formAction", "/teacher/quizzes/" + id + "/questions/" + questionId);
        model.addAttribute("cancelUrl", "/teacher/quizzes/" + id);
        return "teacher/quizzes/question-form";
    }

    @PostMapping("/{id}/questions/{questionId}")
    public String updateQuestion(@PathVariable long id,
                                 @PathVariable long questionId,
                                 @Valid @ModelAttribute("form") QuestionForm form,
                                 BindingResult bindingResult,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("quiz", quizService.requireQuiz(id));
            model.addAttribute("mode", "edit");
            model.addAttribute("formAction", "/teacher/quizzes/" + id + "/questions/" + questionId);
            model.addAttribute("cancelUrl", "/teacher/quizzes/" + id);
            return "teacher/quizzes/question-form";
        }
        try {
            quizService.updateQuestion(id, questionId, form);
            redirectAttributes.addFlashAttribute("successMessage", "Question updated.");
            return "redirect:/teacher/quizzes/" + id;
        } catch (BusinessValidationException ex) {
            bindingResult.reject("business", ex.getMessage());
            model.addAttribute("quiz", quizService.requireQuiz(id));
            model.addAttribute("mode", "edit");
            model.addAttribute("formAction", "/teacher/quizzes/" + id + "/questions/" + questionId);
            model.addAttribute("cancelUrl", "/teacher/quizzes/" + id);
            return "teacher/quizzes/question-form";
        }
    }

    @PostMapping("/{id}/questions/{questionId}/delete")
    public String deleteQuestion(@PathVariable long id, @PathVariable long questionId,
                                 RedirectAttributes redirectAttributes) {
        try {
            quizService.deleteQuestion(id, questionId);
            redirectAttributes.addFlashAttribute("successMessage", "Question deleted.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/teacher/quizzes/" + id;
    }

    @PostMapping("/attempts/{attemptId}/grade")
    public String grade(@PathVariable long attemptId,
                        @RequestParam Map<String, String> fields,
                        RedirectAttributes redirect) {
        try {
            quizService.grade(attemptId, fields);
            redirect.addFlashAttribute("successMessage", "Grade saved.");
        } catch (BusinessValidationException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/teacher/quizzes/attempts/" + attemptId;
    }

    @GetMapping("/attempts/{attemptId}")
    public String attempt(@PathVariable long attemptId, Model model) {
        QuizAttempt attempt = quizService.attemptForTeacher(attemptId);
        model.addAttribute("attempt", attempt);
        model.addAttribute("quiz", quizService.requireQuiz(attempt.getQuizId()));
        model.addAttribute("answers", quizService.answers(attemptId));
        return "teacher/quizzes/attempt";
    }

    @GetMapping("/{id}/results.csv")
    public void resultsCsv(@PathVariable long id, HttpServletResponse response) throws IOException {
        Quiz quiz = quizService.requireQuiz(id);
        List<QuizAttempt> attempts = quizService.attemptsForQuiz(id);
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"quiz-" + id + "-results-" + LocalDate.now() + ".csv\"");
        try (Writer writer = new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8)) {
            writer.write('\uFEFF');
            CsvWriter.writeRow(writer, "Quiz", "Registration Number", "Student", "Email",
                    "Started At", "Submitted At", "Score", "Max Score", "Percentage", "Result");
            for (QuizAttempt attempt : attempts) {
                CsvWriter.writeRow(writer,
                        quiz.getTitle(),
                        attempt.getRegistrationNumber(),
                        attempt.getStudentName(),
                        attempt.getStudentEmail(),
                        attempt.getStartedAt() == null ? "" : DATE_TIME.format(attempt.getStartedAt()),
                        attempt.getSubmittedAt() == null ? "" : DATE_TIME.format(attempt.getSubmittedAt()),
                        attempt.getScore() == null ? "" : attempt.getScore().toString(),
                        String.valueOf(attempt.getMaxScore()),
                        attempt.isSubmitted() ? attempt.getPercentage() + "%" : "",
                        attempt.isSubmitted() ? attempt.getStatusLabel() : "In progress");
            }
            writer.flush();
        }
    }

    @GetMapping("/{id}/results.pdf")
    public void resultsPdf(@PathVariable long id, HttpServletResponse response) throws IOException {
        Quiz quiz = quizService.requireQuiz(id);
        response.setContentType("application/pdf");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"quiz-" + id + "-results-" + LocalDate.now() + ".pdf\"");
        pdfExportService.exportQuizResults(quiz, quizService.attemptsForQuiz(id), response.getOutputStream());
    }

    private String formView(Model model, String mode, Long quizId) {
        model.addAttribute("mode", mode);
        model.addAttribute("formAction", quizId == null ? "/teacher/quizzes" : "/teacher/quizzes/" + quizId);
        model.addAttribute("cancelUrl", quizId == null ? "/teacher/quizzes" : "/teacher/quizzes/" + quizId);
        if (quizId != null) {
            model.addAttribute("quiz", quizService.requireQuiz(quizId));
        }
        return "teacher/quizzes/form";
    }
}
