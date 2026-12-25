package com.studentrecords.dao.impl;

import com.studentrecords.dao.QuizDao;
import com.studentrecords.model.ClassSummary;
import com.studentrecords.model.PerformanceSummary;
import com.studentrecords.model.Quiz;
import com.studentrecords.model.QuizAnswer;
import com.studentrecords.model.QuizAttempt;
import com.studentrecords.model.QuizQuestion;
import com.studentrecords.model.QuizStat;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;

/** All quiz SQL; every value is bound and student-facing reads are ownership scoped. */
@Repository
public class JdbcQuizDao implements QuizDao {

    private static final String QUIZ_SELECT = """
            SELECT q.id, q.title, q.description, q.instructions, q.status, q.duration_minutes,
                   q.total_marks, q.passing_score, q.opens_at, q.closes_at, q.results_released,
                   q.created_by, q.created_at, q.updated_at,
                   (SELECT COUNT(*) FROM quiz_questions qq WHERE qq.quiz_id = q.id) AS question_count,
                   (SELECT COUNT(*) FROM quiz_attempts qa
                     WHERE qa.quiz_id = q.id AND qa.submitted_at IS NOT NULL) AS attempt_count
            FROM quizzes q
            """;

    private static final String ATTEMPT_SELECT = """
            SELECT a.id, a.quiz_id, a.student_id, a.started_at, a.deadline_at, a.submitted_at,
                   a.score, a.max_score, a.passed,
                   q.title AS quiz_title, q.status AS quiz_status,
                   q.duration_minutes AS quiz_duration, q.total_marks AS quiz_total,
                   q.passing_score AS quiz_passing, q.results_released AS quiz_results_released,
                   s.first_name || ' ' || s.last_name AS student_name,
                   s.email AS student_email,
                   s.registration_number
            FROM quiz_attempts a
            JOIN quizzes q ON q.id = a.quiz_id
            JOIN students s ON s.id = a.student_id
            """;

    private static final RowMapper<Quiz> QUIZ_MAPPER = (rs, rowNum) -> mapQuiz(rs);
    private static final RowMapper<QuizQuestion> QUESTION_MAPPER = (rs, rowNum) -> mapQuestion(rs);
    private static final RowMapper<QuizAttempt> ATTEMPT_MAPPER = (rs, rowNum) -> mapAttempt(rs);

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcQuizDao(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Quiz mapQuiz(ResultSet rs) throws SQLException {
        Quiz quiz = new Quiz();
        quiz.setId(rs.getLong("id"));
        quiz.setTitle(rs.getString("title"));
        quiz.setDescription(rs.getString("description"));
        quiz.setInstructions(rs.getString("instructions"));
        quiz.setStatus(rs.getString("status"));
        quiz.setDurationMinutes(rs.getInt("duration_minutes"));
        quiz.setTotalMarks(rs.getInt("total_marks"));
        quiz.setPassingScore(rs.getInt("passing_score"));
        quiz.setOpensAt(rs.getObject("opens_at", LocalDateTime.class));
        quiz.setClosesAt(rs.getObject("closes_at", LocalDateTime.class));
        quiz.setResultsReleased(rs.getBoolean("results_released"));
        quiz.setCreatedBy(rs.getObject("created_by", Long.class));
        quiz.setCreatedAt(toInstant(rs.getObject("created_at", OffsetDateTime.class)));
        quiz.setUpdatedAt(toInstant(rs.getObject("updated_at", OffsetDateTime.class)));
        quiz.setQuestionCount(rs.getInt("question_count"));
        quiz.setAttemptCount(rs.getInt("attempt_count"));
        return quiz;
    }

    private static QuizQuestion mapQuestion(ResultSet rs) throws SQLException {
        QuizQuestion question = new QuizQuestion();
        question.setId(rs.getLong("id"));
        question.setQuizId(rs.getLong("quiz_id"));
        question.setPosition(rs.getInt("position"));
        question.setPrompt(rs.getString("prompt"));
        question.setOptionA(rs.getString("option_a"));
        question.setOptionB(rs.getString("option_b"));
        question.setOptionC(rs.getString("option_c"));
        question.setOptionD(rs.getString("option_d"));
        question.setCorrectOption(rs.getString("correct_option"));
        question.setMarks(rs.getInt("marks"));
        return question;
    }

    private static QuizAttempt mapAttempt(ResultSet rs) throws SQLException {
        QuizAttempt attempt = new QuizAttempt();
        attempt.setId(rs.getLong("id"));
        attempt.setQuizId(rs.getLong("quiz_id"));
        attempt.setStudentId(rs.getLong("student_id"));
        attempt.setStartedAt(rs.getObject("started_at", LocalDateTime.class));
        attempt.setDeadlineAt(rs.getObject("deadline_at", LocalDateTime.class));
        attempt.setSubmittedAt(rs.getObject("submitted_at", LocalDateTime.class));
        attempt.setScore(rs.getObject("score", Integer.class));
        attempt.setMaxScore(rs.getInt("max_score"));
        attempt.setPassed(rs.getObject("passed", Boolean.class));
        attempt.setQuizTitle(rs.getString("quiz_title"));
        attempt.setQuizStatus(rs.getString("quiz_status"));
        attempt.setQuizDurationMinutes(rs.getInt("quiz_duration"));
        attempt.setQuizTotalMarks(rs.getInt("quiz_total"));
        attempt.setPassingScore(rs.getInt("quiz_passing"));
        attempt.setResultsReleased(rs.getBoolean("quiz_results_released"));
        attempt.setStudentName(rs.getString("student_name"));
        attempt.setStudentEmail(rs.getString("student_email"));
        attempt.setRegistrationNumber(rs.getString("registration_number"));
        return attempt;
    }

    private static java.time.Instant toInstant(OffsetDateTime value) {
        return value == null ? null : value.toInstant();
    }

    @Override
    public List<Quiz> findAll() {
        return jdbc.query(QUIZ_SELECT + " ORDER BY q.created_at DESC, q.id DESC",
                new MapSqlParameterSource(), QUIZ_MAPPER);
    }

    @Override
    public Optional<Quiz> findById(long id) {
        return jdbc.query(QUIZ_SELECT + " WHERE q.id = :id",
                new MapSqlParameterSource("id", id), QUIZ_MAPPER).stream().findFirst();
    }

    @Override
    public long insert(Quiz quiz) {
        Long id = jdbc.queryForObject("""
                INSERT INTO quizzes (title, description, instructions, status, duration_minutes,
                                     total_marks, passing_score, opens_at, closes_at, results_released,
                                     created_by, created_at, updated_at)
                VALUES (:title, :description, :instructions, :status, :durationMinutes,
                        :totalMarks, :passingScore, :opensAt, :closesAt, :resultsReleased,
                        :createdBy, now(), now())
                RETURNING id
                """, paramsFor(quiz), Long.class);
        if (id == null) {
            throw new IllegalStateException("Quiz insert did not return an id");
        }
        quiz.setId(id);
        return id;
    }

    @Override
    public int update(Quiz quiz) {
        return jdbc.update("""
                UPDATE quizzes SET
                    title = :title,
                    description = :description,
                    instructions = :instructions,
                    status = :status,
                    duration_minutes = :durationMinutes,
                    total_marks = :totalMarks,
                    passing_score = :passingScore,
                    opens_at = :opensAt,
                    closes_at = :closesAt,
                    results_released = :resultsReleased,
                    updated_at = now()
                WHERE id = :id
                """, paramsFor(quiz).addValue("id", quiz.getId()));
    }

    @Override
    public int delete(long id) {
        return jdbc.update("DELETE FROM quizzes WHERE id = :id", new MapSqlParameterSource("id", id));
    }

    @Override
    public List<QuizQuestion> findQuestions(long quizId) {
        return jdbc.query("""
                SELECT id, quiz_id, position, prompt, option_a, option_b, option_c, option_d,
                       correct_option, marks
                FROM quiz_questions
                WHERE quiz_id = :quizId
                ORDER BY position
                """, new MapSqlParameterSource("quizId", quizId), QUESTION_MAPPER);
    }

    @Override
    public Optional<QuizQuestion> findQuestion(long questionId) {
        return jdbc.query("""
                SELECT id, quiz_id, position, prompt, option_a, option_b, option_c, option_d,
                       correct_option, marks
                FROM quiz_questions WHERE id = :id
                """, new MapSqlParameterSource("id", questionId), QUESTION_MAPPER).stream().findFirst();
    }

    @Override
    public long insertQuestion(QuizQuestion question) {
        Long id = jdbc.queryForObject("""
                INSERT INTO quiz_questions (quiz_id, position, prompt, option_a, option_b,
                                            option_c, option_d, correct_option, marks)
                VALUES (:quizId, :position, :prompt, :optionA, :optionB,
                        :optionC, :optionD, :correctOption, :marks)
                RETURNING id
                """, paramsFor(question), Long.class);
        if (id == null) {
            throw new IllegalStateException("Question insert did not return an id");
        }
        question.setId(id);
        return id;
    }

    @Override
    public int updateQuestion(QuizQuestion question) {
        return jdbc.update("""
                UPDATE quiz_questions SET
                    prompt = :prompt,
                    option_a = :optionA,
                    option_b = :optionB,
                    option_c = :optionC,
                    option_d = :optionD,
                    correct_option = :correctOption,
                    marks = :marks
                WHERE id = :id
                """, paramsFor(question).addValue("id", question.getId()));
    }

    @Override
    public int deleteQuestion(long questionId) {
        return jdbc.update("DELETE FROM quiz_questions WHERE id = :id",
                new MapSqlParameterSource("id", questionId));
    }

    @Override
    public int nextQuestionPosition(long quizId) {
        Integer next = jdbc.queryForObject("""
                SELECT COALESCE(MAX(position), 0) + 1 FROM quiz_questions WHERE quiz_id = :quizId
                """, new MapSqlParameterSource("quizId", quizId), Integer.class);
        return next == null ? 1 : next;
    }

    @Override
    public int sumQuestionMarks(long quizId) {
        Integer total = jdbc.queryForObject("""
                SELECT COALESCE(SUM(marks), 0) FROM quiz_questions WHERE quiz_id = :quizId
                """, new MapSqlParameterSource("quizId", quizId), Integer.class);
        return total == null ? 0 : total;
    }

    @Override
    public void syncTotalMarks(long quizId) {
        jdbc.update("""
                UPDATE quizzes SET
                    total_marks = (SELECT COALESCE(SUM(marks), 0) FROM quiz_questions WHERE quiz_id = :quizId),
                    updated_at = now()
                WHERE id = :quizId
                """, new MapSqlParameterSource("quizId", quizId));
    }

    @Override
    public int countQuestions(long quizId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM quiz_questions WHERE quiz_id = :quizId
                """, new MapSqlParameterSource("quizId", quizId), Integer.class);
        return count == null ? 0 : count;
    }

    @Override
    public List<Quiz> findUpcoming() {
        return jdbc.query(QUIZ_SELECT + """
                 WHERE q.status = 'PUBLISHED' AND q.opens_at > now()
                   AND EXISTS (SELECT 1 FROM quiz_questions qq WHERE qq.quiz_id = q.id)
                 ORDER BY q.opens_at, q.id
                """, new MapSqlParameterSource(), QUIZ_MAPPER);
    }

    @Override
    public List<Quiz> findAvailable() {
        return jdbc.query(QUIZ_SELECT + """
                 WHERE q.status = 'PUBLISHED'
                   AND (q.opens_at IS NULL OR q.opens_at <= now())
                   AND (q.closes_at IS NULL OR q.closes_at > now())
                   AND EXISTS (SELECT 1 FROM quiz_questions qq WHERE qq.quiz_id = q.id)
                 ORDER BY COALESCE(q.opens_at, TIMESTAMP '1970-01-01') ASC, q.id ASC
                """, new MapSqlParameterSource(), QUIZ_MAPPER);
    }

    @Override
    public Optional<Quiz> findAvailableById(long quizId) {
        return jdbc.query(QUIZ_SELECT + """
                 WHERE q.id = :id
                   AND q.status = 'PUBLISHED'
                   AND (q.opens_at IS NULL OR q.opens_at <= now())
                   AND (q.closes_at IS NULL OR q.closes_at > now())
                   AND EXISTS (SELECT 1 FROM quiz_questions qq WHERE qq.quiz_id = q.id)
                """, new MapSqlParameterSource("id", quizId), QUIZ_MAPPER).stream().findFirst();
    }

    @Override
    public Optional<QuizAttempt> findAttempt(long quizId, long studentId) {
        return jdbc.query(ATTEMPT_SELECT + " WHERE a.quiz_id = :quizId AND a.student_id = :studentId",
                new MapSqlParameterSource("quizId", quizId).addValue("studentId", studentId),
                ATTEMPT_MAPPER).stream().findFirst();
    }

    @Override
    public Optional<QuizAttempt> findAttemptById(long attemptId) {
        return jdbc.query(ATTEMPT_SELECT + " WHERE a.id = :id",
                new MapSqlParameterSource("id", attemptId), ATTEMPT_MAPPER).stream().findFirst();
    }

    @Override
    public Optional<QuizAttempt> findAttemptForStudent(long attemptId, long studentId) {
        return jdbc.query(ATTEMPT_SELECT + " WHERE a.id = :id AND a.student_id = :studentId",
                new MapSqlParameterSource("id", attemptId).addValue("studentId", studentId),
                ATTEMPT_MAPPER).stream().findFirst();
    }

    @Override
    public long insertAttempt(QuizAttempt attempt) {
        Long id = jdbc.queryForObject("""
                INSERT INTO quiz_attempts (quiz_id, student_id, started_at, deadline_at, max_score)
                VALUES (:quizId, :studentId, now(), :deadlineAt, :maxScore)
                RETURNING id
                """, new MapSqlParameterSource()
                .addValue("quizId", attempt.getQuizId())
                .addValue("studentId", attempt.getStudentId())
                .addValue("deadlineAt", attempt.getDeadlineAt())
                .addValue("maxScore", attempt.getMaxScore()), Long.class);
        if (id == null) {
            throw new IllegalStateException("Attempt insert did not return an id");
        }
        attempt.setId(id);
        return id;
    }

    @Override
    public int markSubmitted(long attemptId, int score, int maxScore, boolean passed) {
        return jdbc.update("""
                UPDATE quiz_attempts SET
                    submitted_at = now(),
                    score = :score,
                    max_score = :maxScore,
                    passed = :passed
                WHERE id = :id AND submitted_at IS NULL
                """, new MapSqlParameterSource("id", attemptId)
                .addValue("score", score)
                .addValue("maxScore", maxScore)
                .addValue("passed", passed));
    }

    @Override
    public void insertAnswers(long attemptId, List<QuizAnswer> answers) {
        if (answers.isEmpty()) {
            return;
        }
        SqlParameterSource[] batch = answers.stream()
                .map(answer -> new MapSqlParameterSource()
                        .addValue("attemptId", attemptId)
                        .addValue("questionId", answer.getQuestionId())
                        .addValue("selectedOption", answer.getSelectedOption())
                        .addValue("correct", answer.isCorrect())
                        .addValue("marksAwarded", answer.getMarksAwarded()))
                .toArray(SqlParameterSource[]::new);
        jdbc.batchUpdate("""
                INSERT INTO quiz_answers (attempt_id, question_id, selected_option, correct, marks_awarded)
                VALUES (:attemptId, :questionId, :selectedOption, :correct, :marksAwarded)
                """, batch);
    }

    @Override
    public List<QuizAnswer> findAnswers(long attemptId) {
        return jdbc.query("""
                SELECT qa.question_id, q.position, q.prompt, q.option_a, q.option_b, q.option_c, q.option_d,
                       q.correct_option, qa.selected_option, qa.correct, q.marks, qa.marks_awarded
                FROM quiz_answers qa
                JOIN quiz_questions q ON q.id = qa.question_id
                WHERE qa.attempt_id = :attemptId
                ORDER BY q.position
                """, new MapSqlParameterSource("attemptId", attemptId), (rs, rowNum) -> {
            QuizAnswer answer = new QuizAnswer();
            answer.setQuestionId(rs.getLong("question_id"));
            answer.setPosition(rs.getInt("position"));
            answer.setPrompt(rs.getString("prompt"));
            answer.setOptionA(rs.getString("option_a"));
            answer.setOptionB(rs.getString("option_b"));
            answer.setOptionC(rs.getString("option_c"));
            answer.setOptionD(rs.getString("option_d"));
            answer.setCorrectOption(rs.getString("correct_option"));
            answer.setSelectedOption(rs.getString("selected_option"));
            answer.setCorrect(rs.getBoolean("correct"));
            answer.setMarks(rs.getInt("marks"));
            answer.setMarksAwarded(rs.getInt("marks_awarded"));
            return answer;
        });
    }

    @Override
    public List<QuizAttempt> findAttemptsForQuiz(long quizId) {
        return jdbc.query(ATTEMPT_SELECT
                        + " WHERE a.quiz_id = :quizId ORDER BY a.submitted_at DESC NULLS LAST, a.started_at DESC",
                new MapSqlParameterSource("quizId", quizId), ATTEMPT_MAPPER);
    }

    @Override
    public List<QuizAttempt> findAttemptsForStudent(long studentId) {
        return jdbc.query(ATTEMPT_SELECT
                        + " WHERE a.student_id = :studentId ORDER BY a.started_at DESC",
                new MapSqlParameterSource("studentId", studentId), ATTEMPT_MAPPER);
    }

    @Override
    public List<QuizAttempt> findRecentAttempts(int limit) {
        return jdbc.query(ATTEMPT_SELECT
                        + " WHERE a.submitted_at IS NOT NULL ORDER BY a.submitted_at DESC LIMIT :limit",
                new MapSqlParameterSource("limit", Math.max(1, limit)), ATTEMPT_MAPPER);
    }

    @Override
    public List<QuizStat> findQuizStats() {
        return jdbc.query("""
                SELECT q.id, q.title, q.status,
                       COUNT(a.id) FILTER (WHERE a.submitted_at IS NOT NULL) AS attempts,
                       COALESCE(ROUND(AVG(CASE WHEN a.submitted_at IS NOT NULL AND a.max_score > 0
                                               THEN a.score * 100.0 / a.max_score END)), 0) AS average_percent,
                       COALESCE(ROUND(100.0 * COUNT(a.id) FILTER (WHERE a.passed)
                                      / NULLIF(COUNT(a.id) FILTER (WHERE a.submitted_at IS NOT NULL), 0)), 0) AS pass_rate
                FROM quizzes q
                LEFT JOIN quiz_attempts a ON a.quiz_id = q.id
                GROUP BY q.id, q.title, q.status, q.created_at
                ORDER BY q.created_at DESC, q.id DESC
                """, new MapSqlParameterSource(), (rs, rowNum) -> new QuizStat(
                rs.getLong("id"),
                rs.getString("title"),
                rs.getString("status"),
                rs.getInt("attempts"),
                rs.getInt("average_percent"),
                rs.getInt("pass_rate")));
    }

    @Override
    public ClassSummary findClassSummary() {
        return jdbc.queryForObject("""
                SELECT (SELECT COUNT(*) FROM quizzes WHERE status = 'PUBLISHED') AS published_quizzes,
                       COUNT(*) FILTER (WHERE submitted_at IS NOT NULL) AS total_attempts,
                       COALESCE(ROUND(AVG(CASE WHEN submitted_at IS NOT NULL AND max_score > 0
                                               THEN score * 100.0 / max_score END)), 0) AS average_percent,
                       COALESCE(ROUND(100.0 * COUNT(*) FILTER (WHERE passed)
                                      / NULLIF(COUNT(*) FILTER (WHERE submitted_at IS NOT NULL), 0)), 0) AS pass_rate,
                       COUNT(*) FILTER (WHERE submitted_at IS NOT NULL AND passed = FALSE) AS failed_attempts
                FROM quiz_attempts
                """, new MapSqlParameterSource(), (rs, rowNum) -> new ClassSummary(
                rs.getLong("published_quizzes"),
                rs.getLong("total_attempts"),
                rs.getInt("average_percent"),
                rs.getInt("pass_rate"),
                rs.getLong("failed_attempts")));
    }

    @Override
    public PerformanceSummary findStudentPerformance(long studentId, boolean releasedOnly) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FILTER (WHERE submitted_at IS NOT NULL) AS attempts,
                       COALESCE(ROUND(AVG(CASE WHEN submitted_at IS NOT NULL AND max_score > 0
                                               THEN score * 100.0 / max_score END)), 0) AS average_percent,
                       COUNT(*) FILTER (WHERE passed) AS passed,
                       COUNT(*) FILTER (WHERE submitted_at IS NOT NULL AND passed = FALSE) AS failed,
                       COALESCE(MAX(CASE WHEN submitted_at IS NOT NULL AND max_score > 0
                                         THEN ROUND(score * 100.0 / max_score) END), 0) AS best_percent
                FROM quiz_attempts
                WHERE student_id = :studentId
                  AND (NOT :releasedOnly OR quiz_id IN (SELECT id FROM quizzes WHERE results_released))
                """, new MapSqlParameterSource("studentId", studentId).addValue("releasedOnly", releasedOnly),
                (rs, rowNum) -> new PerformanceSummary(
                rs.getInt("attempts"),
                rs.getInt("average_percent"),
                rs.getInt("passed"),
                rs.getInt("failed"),
                rs.getInt("best_percent")));
    }

    @Override
    public void lockQuiz(long quizId) {
        jdbc.queryForList("SELECT id FROM quizzes WHERE id=:id FOR UPDATE",
                Map.of("id", quizId), Long.class);
    }

    @Override
    public boolean hasAttempts(long quizId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM quiz_attempts WHERE quiz_id=:id)",
                Map.of("id", quizId), Boolean.class));
    }

    @Override
    public Map<Long, String> drafts(long attemptId) {
        var selections = new HashMap<Long, String>();
        jdbc.query("SELECT question_id, choice FROM quiz_drafts WHERE attempt_id=:id",
                Map.of("id", attemptId), rs -> {
                    selections.put(rs.getLong(1), rs.getString(2));
                });
        return selections;
    }

    @Override
    public int saveDraft(long attemptId, long questionId, String choice) {
        return jdbc.update("""
                INSERT INTO quiz_drafts(attempt_id, question_id, choice)
                SELECT a.id, q.id, :choice FROM quiz_attempts a
                JOIN quiz_questions q ON q.quiz_id=a.quiz_id
                WHERE a.id=:id AND q.id=:question AND a.submitted_at IS NULL
                  AND a.deadline_at > clock_timestamp()
                FOR UPDATE OF a
                ON CONFLICT (attempt_id, question_id) DO UPDATE SET choice=excluded.choice
                """, Map.of("id", attemptId, "question", questionId, "choice", choice));
    }

    @Override
    public void clearDrafts(long attemptId) {
        jdbc.update("DELETE FROM quiz_drafts WHERE attempt_id=:id", Map.of("id", attemptId));
    }

    @Override
    public void updateAward(long attemptId, long questionId, int marks) {
        jdbc.update("""
                UPDATE quiz_answers SET marks_awarded=:marks WHERE attempt_id=:id AND question_id=:question
                """, Map.of("id", attemptId, "question", questionId, "marks", marks));
    }

    @Override
    public void updateGrade(long attemptId, int score, boolean passed) {
        jdbc.update("UPDATE quiz_attempts SET score=:score, passed=:passed WHERE id=:id",
                Map.of("id", attemptId, "score", score, "passed", passed));
    }

    private MapSqlParameterSource paramsFor(Quiz quiz) {
        return new MapSqlParameterSource()
                .addValue("title", quiz.getTitle())
                .addValue("description", quiz.getDescription())
                .addValue("instructions", quiz.getInstructions())
                .addValue("status", quiz.getStatus())
                .addValue("durationMinutes", quiz.getDurationMinutes())
                .addValue("totalMarks", quiz.getTotalMarks())
                .addValue("passingScore", quiz.getPassingScore())
                .addValue("opensAt", quiz.getOpensAt())
                .addValue("closesAt", quiz.getClosesAt())
                .addValue("resultsReleased", quiz.isResultsReleased())
                .addValue("createdBy", quiz.getCreatedBy());
    }

    private MapSqlParameterSource paramsFor(QuizQuestion question) {
        return new MapSqlParameterSource()
                .addValue("quizId", question.getQuizId())
                .addValue("position", question.getPosition())
                .addValue("prompt", question.getPrompt())
                .addValue("optionA", question.getOptionA())
                .addValue("optionB", question.getOptionB())
                .addValue("optionC", question.getOptionC())
                .addValue("optionD", question.getOptionD())
                .addValue("correctOption", question.getCorrectOption())
                .addValue("marks", question.getMarks());
    }
}
