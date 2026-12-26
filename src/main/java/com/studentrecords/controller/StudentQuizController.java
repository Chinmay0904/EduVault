package com.studentrecords.controller;

import com.studentrecords.dao.StudentDao;
import com.studentrecords.dao.UserDao;
import com.studentrecords.exception.QuizNotFoundException;
import com.studentrecords.model.AppUser;
import com.studentrecords.model.Quiz;
import com.studentrecords.model.QuizAttempt;
import com.studentrecords.model.QuizQuestion;
import com.studentrecords.model.Student;
import com.studentrecords.service.QuizService;
import com.studentrecords.service.AttendanceService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Student portal: home dashboard, quizzes and results. Every lookup is scoped to the
 * studentId attached to the signed-in account, so a student cannot read another
 * student's attempt by guessing an id.
 */
@Controller
@RequestMapping("/student")
public class StudentQuizController {

    private final QuizService quizService;
    private final UserDao userDao;
    private final StudentDao studentDao;

    private final AttendanceService attendance;

    public StudentQuizController(QuizService quizService, UserDao userDao, StudentDao studentDao, AttendanceService attendance) {
        this.attendance = attendance;
        this.quizService = quizService;
        this.userDao = userDao;
        this.studentDao = studentDao;
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        Student student = currentStudent(authentication);
        model.addAttribute("att", attendance.overall(student.getId()));
        List<Quiz> quizzes = quizService.availableQuizzes();
        List<QuizAttempt> attempts = quizService.attemptsForStudent(student.getId());
        Map<Long, QuizAttempt> attemptByQuiz = new LinkedHashMap<>();
        attempts.forEach(attempt -> attemptByQuiz.put(attempt.getQuizId(), attempt));
        List<QuizAttempt> submitted = attempts.stream()
                .filter(QuizAttempt::isSubmitted)
                .limit(5)
                .toList();
        model.addAttribute("student", student);
        model.addAttribute("upcoming", quizService.upcomingQuizzes());
        model.addAttribute("quizzes", quizzes);
        model.addAttribute("attempts", attempts);
        model.addAttribute("attemptByQuiz", attemptByQuiz);
        model.addAttribute("submitted", submitted);
        model.addAttribute("performance", quizService.performance(student.getId()));
        return "student/dashboard";
    }

    @GetMapping("/quizzes")
    public String quizzes(Authentication authentication, Model model) {
        Student student = currentStudent(authentication);
        List<Quiz> quizzes = quizService.availableQuizzes();
        List<QuizAttempt> attempts = quizService.attemptsForStudent(student.getId());
        Map<Long, QuizAttempt> attemptByQuiz = new LinkedHashMap<>();
        attempts.forEach(attempt -> attemptByQuiz.put(attempt.getQuizId(), attempt));
        model.addAttribute("upcoming", quizService.upcomingQuizzes());
        model.addAttribute("quizzes", quizzes);
        model.addAttribute("attempts", attempts);
        model.addAttribute("attemptByQuiz", attemptByQuiz);
        return "student/quizzes/list";
    }

    @GetMapping("/quizzes/{id}")
    public String quiz(@PathVariable long id, Authentication authentication, Model model) {
        Student student = currentStudent(authentication);
        Quiz quiz = quizService.requireAvailableQuiz(id);
        QuizAttempt attempt = quizService.attemptForQuiz(id, student.getId());
        if (attempt != null && attempt.isSubmitted()) {
            return "redirect:/student/results/" + attempt.getId();
        }
        if (attempt != null) {
            return "redirect:/student/attempts/" + attempt.getId();
        }
        model.addAttribute("quiz", quiz);
        return "student/quizzes/detail";
    }

    @PostMapping("/quizzes/{id}/start")
    public String start(@PathVariable long id, Authentication authentication) {
        Student student = currentStudent(authentication);
        QuizAttempt attempt = quizService.startAttempt(id, student.getId());
        return "redirect:/student/attempts/" + attempt.getId();
    }

    @GetMapping("/attempts/{id}")
    public String attempt(@PathVariable long id, Authentication authentication, Model model) {
        Student student = currentStudent(authentication);
        QuizAttempt attempt = quizService.attemptForStudent(id, student.getId());
        if (attempt.isSubmitted()) {
            return "redirect:/student/results/" + id;
        }
        if (attempt.isExpired()) {
            quizService.submitAttempt(id, student.getId(), Map.of());
            return "redirect:/student/results/" + id;
        }
        Quiz quiz = quizService.requireQuiz(attempt.getQuizId());
        List<QuizQuestion> questions = quizService.questions(quiz.getId());
        long remaining = Math.max(0, Duration.between(LocalDateTime.now(), attempt.getDeadlineAt()).getSeconds());
        model.addAttribute("attempt", attempt);
        model.addAttribute("quiz", quiz);
        model.addAttribute("questions", questions);
        model.addAttribute("drafts", quizService.drafts(id, student.getId()));
        model.addAttribute("remainingSeconds", remaining);
        return "student/quizzes/take";
    }

    @PostMapping("/attempts/{id}/draft")
    public ResponseEntity<Void> draft(@PathVariable long id, @RequestParam long question,
                                                               @RequestParam String choice, Authentication authentication) {
        boolean saved = quizService.saveDraft(id, currentStudent(authentication).getId(), question, choice);
        return ResponseEntity.status(saved ? 204 : 409).build();
    }

    @PostMapping("/attempts/{id}/submit")
    public String submit(@PathVariable long id,
                         @RequestParam Map<String, String> params,
                         Authentication authentication,
                         RedirectAttributes redirectAttributes) {
        Student student = currentStudent(authentication);
        Map<Long, String> selections = new LinkedHashMap<>();
        params.forEach((key, value) -> {
            if (key.startsWith("q_")) {
                try {
                    selections.put(Long.parseLong(key.substring(2)), value);
                } catch (NumberFormatException ignored) {
                    // Ignore malformed keys rather than failing the whole submission.
                }
            }
        });
        quizService.submitAttempt(id, student.getId(), selections);
        redirectAttributes.addFlashAttribute("successMessage", "Your quiz was submitted.");
        return "redirect:/student/results/" + id;
    }

    @GetMapping("/results")
    public String results(Authentication authentication, Model model) {
        Student student = currentStudent(authentication);
        model.addAttribute("attempts", quizService.attemptsForStudent(student.getId()));
        model.addAttribute("performance", quizService.performance(student.getId()));
        return "student/results/list";
    }

    @GetMapping("/results/{id}")
    public String result(@PathVariable long id, Authentication authentication, Model model) {
        Student student = currentStudent(authentication);
        QuizAttempt attempt = quizService.attemptForStudent(id, student.getId());
        if (!attempt.isSubmitted()) {
            return "redirect:/student/attempts/" + id;
        }
        model.addAttribute("attempt", attempt);
        model.addAttribute("released", attempt.isResultsReleased());
        if (attempt.isResultsReleased()) {
            model.addAttribute("answers", quizService.answers(id));
        }
        return "student/results/detail";
    }

    private Student currentStudent(Authentication authentication) {
        AppUser account = userDao.findByEmail(authentication.getName())
                .orElseThrow(() -> new QuizNotFoundException("Your student account was not found."));
        if (account.getStudentId() == null) {
            throw new QuizNotFoundException("This account is not linked to a student record.");
        }
        return studentDao.findById(account.getStudentId())
                .orElseThrow(() -> new QuizNotFoundException("Your student record was not found."));
    }
}
