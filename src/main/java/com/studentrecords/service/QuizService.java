package com.studentrecords.service;

import com.studentrecords.dao.QuizDao;
import com.studentrecords.dao.UserDao;
import com.studentrecords.dto.QuestionForm;
import com.studentrecords.dto.QuizForm;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.exception.QuizAttemptNotFoundException;
import com.studentrecords.exception.QuizNotFoundException;
import com.studentrecords.model.AppUser;
import com.studentrecords.model.ClassSummary;
import com.studentrecords.model.PerformanceSummary;
import com.studentrecords.model.Quiz;
import com.studentrecords.model.QuizAnswer;
import com.studentrecords.model.QuizAttempt;
import com.studentrecords.model.QuizQuestion;
import com.studentrecords.model.QuizStat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Business rules for quizzes, timed attempts and automatic grading. */
@Service
public class QuizService {

    private static final Logger log = LoggerFactory.getLogger(QuizService.class);
    private static final int SUBMISSION_GRACE_SECONDS = 60;

    private final QuizDao quizDao;
    private final UserDao userDao;

    public QuizService(QuizDao quizDao, UserDao userDao) {
        this.quizDao = quizDao;
        this.userDao = userDao;
    }

    @Transactional(readOnly = true)
    public List<Quiz> listQuizzes() {
        return quizDao.findAll();
    }

    @Transactional(readOnly = true)
    public Quiz requireQuiz(long quizId) {
        return quizDao.findById(quizId)
                .orElseThrow(() -> new QuizNotFoundException("Quiz " + quizId + " was not found."));
    }

    @Transactional
    public long createQuiz(QuizForm form, String teacherEmail) {
        validateWindow(form);
        Quiz quiz = new Quiz();
        form.applyTo(quiz);
        quiz.setCreatedBy(teacherId(teacherEmail));
        validatePassingScore(quiz, 0);
        if ("PUBLISHED".equals(quiz.getStatus())) {
            throw new BusinessValidationException("status", "Add at least one question before publishing.");
        }
        long id = quizDao.insert(quiz);
        log.info("Created quiz id={}", id);
        return id;
    }

    @Transactional
    public void updateQuiz(long quizId, QuizForm form) {
        quizDao.lockQuiz(quizId);
        validateWindow(form);
        Quiz quiz = requireQuiz(quizId);
        if (quizDao.hasAttempts(quizId) && form.getPassingScore() != quiz.getPassingScore()) {
            throw new BusinessValidationException("passingScore", "Passing score is fixed after the first attempt.");
        }
        form.applyTo(quiz);
        quiz.setTotalMarks(quizDao.sumQuestionMarks(quizId));
        validatePassingScore(quiz, quiz.getTotalMarks());
        if ("PUBLISHED".equals(quiz.getStatus()) && quiz.getTotalMarks() <= 0) {
            throw new BusinessValidationException("status", "Add at least one question before publishing.");
        }
        quizDao.update(quiz);
    }

    @Transactional
    public void deleteQuiz(long quizId) {
        if (quizDao.delete(quizId) == 0) {
            throw new QuizNotFoundException("Quiz " + quizId + " was not found.");
        }
        log.info("Deleted quiz id={}", quizId);
    }

    @Transactional(readOnly = true)
    public List<QuizQuestion> questions(long quizId) {
        requireQuiz(quizId);
        return quizDao.findQuestions(quizId);
    }

    @Transactional(readOnly = true)
    public QuizQuestion requireQuestion(long quizId, long questionId) {
        QuizQuestion question = quizDao.findQuestion(questionId)
                .orElseThrow(() -> new QuizNotFoundException("Question " + questionId + " was not found."));
        if (!question.getQuizId().equals(quizId)) {
            throw new QuizNotFoundException("Question " + questionId + " does not belong to this quiz.");
        }
        return question;
    }

    @Transactional
    public long addQuestion(long quizId, QuestionForm form) {
        checkQuestionsEditable(quizId);
        requireQuiz(quizId);
        QuizQuestion question = form.toQuestion();
        question.setQuizId(quizId);
        question.setPosition(quizDao.nextQuestionPosition(quizId));
        long id = quizDao.insertQuestion(question);
        afterQuestionChange(quizId);
        log.info("Added question id={} to quiz id={}", id, quizId);
        return id;
    }

    @Transactional
    public void updateQuestion(long quizId, long questionId, QuestionForm form) {
        checkQuestionsEditable(quizId);
        QuizQuestion question = requireQuestion(quizId, questionId);
        form.applyTo(question);
        quizDao.updateQuestion(question);
        afterQuestionChange(quizId);
    }

    @Transactional
    public void deleteQuestion(long quizId, long questionId) {
        checkQuestionsEditable(quizId);
        requireQuestion(quizId, questionId);
        quizDao.deleteQuestion(questionId);
        afterQuestionChange(quizId);
    }

    /** Drafts can grow one question at a time. Published quizzes must remain gradable. */
    private void afterQuestionChange(long quizId) {
        quizDao.syncTotalMarks(quizId);
        Quiz quiz = requireQuiz(quizId);
        if (quiz.isPublished() && quiz.getTotalMarks() == 0) {
            throw new BusinessValidationException("status", "Close the quiz before removing its last question.");
        }
        if (quiz.isPublished() && quiz.getPassingScore() > quiz.getTotalMarks()) {
            throw new BusinessValidationException("passingScore",
                    "Passing score cannot exceed the quiz total of " + quiz.getTotalMarks() + " marks.");
        }
    }

    @Transactional
    public void publish(long quizId) {
        quizDao.lockQuiz(quizId);
        Quiz quiz = requireQuiz(quizId);
        int questionCount = quizDao.countQuestions(quizId);
        if (questionCount == 0) {
            throw new BusinessValidationException("status", "Add at least one question before publishing.");
        }
        int total = quizDao.sumQuestionMarks(quizId);
        if (quiz.getPassingScore() > total) {
            throw new BusinessValidationException("passingScore",
                    "Passing score cannot exceed the quiz total of " + total + " marks.");
        }
        quiz.setStatus("PUBLISHED");
        quiz.setTotalMarks(total);
        quizDao.update(quiz);
        log.info("Published quiz id={}", quizId);
    }

    @Transactional
    public void close(long quizId) {
        quizDao.lockQuiz(quizId);
        Quiz quiz = requireQuiz(quizId);
        quiz.setStatus("CLOSED");
        quizDao.update(quiz);
    }

    @Transactional
    public void setResultsReleased(long quizId, boolean released) {
        quizDao.lockQuiz(quizId);
        Quiz quiz = requireQuiz(quizId);
        quiz.setResultsReleased(released);
        quizDao.update(quiz);
    }

    @Transactional(readOnly = true)
    public List<Quiz> upcomingQuizzes() {
        return quizDao.findUpcoming();
    }

    @Transactional(readOnly = true)
    public List<Quiz> availableQuizzes() {
        return quizDao.findAvailable();
    }

    @Transactional(readOnly = true)
    public Quiz requireAvailableQuiz(long quizId) {
        return quizDao.findAvailableById(quizId)
                .orElseThrow(() -> new QuizNotFoundException("This quiz is not available right now."));
    }

    @Transactional(readOnly = true)
    public QuizAttempt attemptForStudent(long attemptId, long studentId) {
        return quizDao.findAttemptForStudent(attemptId, studentId)
                .orElseThrow(QuizAttemptNotFoundException::new);
    }

    @Transactional(readOnly = true)
    public QuizAttempt attemptForTeacher(long attemptId) {
        return quizDao.findAttemptById(attemptId)
                .orElseThrow(QuizAttemptNotFoundException::new);
    }

    @Transactional(readOnly = true)
    public QuizAttempt attemptForQuiz(long quizId, long studentId) {
        return quizDao.findAttempt(quizId, studentId).orElse(null);
    }

    /**
     * Starts (or resumes) the single attempt a student may make on a quiz.
     * The deadline is fixed on the server at start time.
     */
    @Transactional
    public QuizAttempt startAttempt(long quizId, long studentId) {
        quizDao.lockQuiz(quizId);
        Quiz quiz = requireAvailableQuiz(quizId);
        var existing = quizDao.findAttempt(quizId, studentId);
        if (existing.isPresent()) {
            return existing.get();
        }
        int total = quizDao.sumQuestionMarks(quizId);
        if (total <= 0) {
            throw new BusinessValidationException("quiz", "This quiz has no questions yet.");
        }
        QuizAttempt attempt = new QuizAttempt();
        attempt.setQuizId(quizId);
        attempt.setStudentId(studentId);
        attempt.setDeadlineAt(LocalDateTime.now().plusMinutes(quiz.getDurationMinutes()));
        attempt.setMaxScore(total);
        attempt.setId(quizDao.insertAttempt(attempt));
        return attempt;
    }

    @Transactional
    public boolean saveDraft(long attemptId, long studentId, long questionId, String choice) {
        QuizAttempt attempt = attemptForStudent(attemptId, studentId);
        String option = normalize(choice);
        return option != null && !attempt.isSubmitted() && !attempt.isExpired()
                && quizDao.saveDraft(attemptId, questionId, option) == 1;
    }

    @Transactional(readOnly = true)
    public Map<Long, String> drafts(long attemptId, long studentId) {
        attemptForStudent(attemptId, studentId);
        return quizDao.drafts(attemptId);
    }

    @Transactional
    public void grade(long attemptId, Map<String, String> fields) {
        QuizAttempt attempt = attemptForTeacher(attemptId);
        quizDao.lockQuiz(attempt.getQuizId());
        Quiz quiz = requireQuiz(attempt.getQuizId());
        if (!attempt.isSubmitted() || quiz.isResultsReleased()) {
            throw new BusinessValidationException("grade", "Only submitted, unreleased work can be graded.");
        }
        int total = 0;
        for (QuizAnswer answer : answers(attemptId)) {
            String value = fields.get("marks_" + answer.getQuestionId());
            if (value == null || !value.matches("[0-9]{1,3}") || Integer.parseInt(value) > answer.getMarks()) {
                throw new BusinessValidationException("grade", "Enter whole marks from zero to each question maximum.");
            }
            int marks = Integer.parseInt(value);
            quizDao.updateAward(attemptId, answer.getQuestionId(), marks);
            total += marks;
        }
        if (total > attempt.getMaxScore()) {
            throw new BusinessValidationException("grade", "Total exceeds the attempt maximum.");
        }
        quizDao.updateGrade(attemptId, total, total >= quiz.getPassingScore());
    }

    private void checkQuestionsEditable(long quizId) {
        quizDao.lockQuiz(quizId);
        if (quizDao.hasAttempts(quizId)) {
            throw new BusinessValidationException("status", "Questions are locked after the first attempt.");
        }
    }

    @Transactional(readOnly = true)
    public List<QuizAnswer> answers(long attemptId) {
        return quizDao.findAnswers(attemptId);
    }

    /**
     * Grades the submitted options, stores one answer row per question and closes the attempt.
     * A late request beyond the grace period is graded only from previously saved drafts.
     */
    @Transactional
    public QuizAttempt submitAttempt(long attemptId, long studentId, Map<Long, String> selectedOptions) {
        QuizAttempt attempt = attemptForStudent(attemptId, studentId);
        if (attempt.isSubmitted()) {
            return attempt;
        }
        Quiz quiz = requireQuiz(attempt.getQuizId());
        List<QuizQuestion> questions = quizDao.findQuestions(quiz.getId());
        boolean late = LocalDateTime.now().isAfter(attempt.getDeadlineAt().plusSeconds(SUBMISSION_GRACE_SECONDS));

        List<QuizAnswer> answers = new ArrayList<>();
        Map<Long, String> saved = quizDao.drafts(attemptId);
        int score = 0;
        for (QuizQuestion question : questions) {
            String selected = late || !selectedOptions.containsKey(question.getId())
                    ? saved.get(question.getId()) : normalize(selectedOptions.get(question.getId()));
            boolean correct = selected != null && selected.equals(question.getCorrectOption());
            int awarded = correct ? question.getMarks() : 0;
            score += awarded;

            QuizAnswer answer = new QuizAnswer();
            answer.setQuestionId(question.getId());
            answer.setSelectedOption(selected);
            answer.setCorrect(correct);
            answer.setMarksAwarded(awarded);
            answers.add(answer);
        }
        int maxScore = questions.stream().mapToInt(QuizQuestion::getMarks).sum();
        boolean passed = score >= quiz.getPassingScore();

        int updated = quizDao.markSubmitted(attemptId, score, maxScore, passed);
        if (updated == 0) {
            return attemptForStudent(attemptId, studentId);
        }
        quizDao.insertAnswers(attemptId, answers);
        quizDao.clearDrafts(attemptId);
        log.info("Graded quiz attempt id={}", attemptId);
        return attemptForStudent(attemptId, studentId);
    }

    @Transactional(readOnly = true)
    public List<QuizAttempt> attemptsForQuiz(long quizId) {
        return quizDao.findAttemptsForQuiz(quizId);
    }

    @Transactional(readOnly = true)
    public List<QuizAttempt> attemptsForStudent(long studentId) {
        return quizDao.findAttemptsForStudent(studentId);
    }

    @Transactional(readOnly = true)
    public PerformanceSummary teacherPerformance(long studentId) {
        return quizDao.findStudentPerformance(studentId, false);
    }

    @Transactional(readOnly = true)
    public PerformanceSummary performance(long studentId) {
        PerformanceSummary summary = quizDao.findStudentPerformance(studentId, true);
        return summary == null ? PerformanceSummary.empty() : summary;
    }

    @Transactional(readOnly = true)
    public ClassSummary classSummary() {
        return quizDao.findClassSummary();
    }

    @Transactional(readOnly = true)
    public List<QuizStat> quizStats() {
        return quizDao.findQuizStats();
    }

    @Transactional(readOnly = true)
    public List<QuizAttempt> recentAttempts(int limit) {
        return quizDao.findRecentAttempts(limit);
    }

    private Long teacherId(String email) {
        if (email == null) {
            return null;
        }
        return userDao.findByEmail(email).map(AppUser::getId).orElse(null);
    }

    private static void validateWindow(QuizForm form) {
        if (form.getOpensAt() != null && form.getClosesAt() != null
                && !form.getClosesAt().isAfter(form.getOpensAt())) {
            throw new BusinessValidationException("closesAt", "Closing time must be after the opening time.");
        }
    }

    private static void validatePassingScore(Quiz quiz, int totalMarks) {
        if (totalMarks > 0 && quiz.getPassingScore() > totalMarks) {
            throw new BusinessValidationException("passingScore",
                    "Passing score cannot exceed the quiz total of " + totalMarks + " marks.");
        }
    }

    private static String normalize(String option) {
        if (option == null) {
            return null;
        }
        String normalized = option.trim().toUpperCase(Locale.ROOT);
        return normalized.matches("[A-D]") ? normalized : null;
    }
}
