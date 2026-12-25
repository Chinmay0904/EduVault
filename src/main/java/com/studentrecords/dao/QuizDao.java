package com.studentrecords.dao;

import com.studentrecords.model.ClassSummary;
import com.studentrecords.model.PerformanceSummary;
import com.studentrecords.model.Quiz;
import com.studentrecords.model.QuizAnswer;
import com.studentrecords.model.QuizAttempt;
import com.studentrecords.model.QuizQuestion;
import com.studentrecords.model.QuizStat;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Persistence contract for quizzes and student attempts. */
public interface QuizDao {

    List<Quiz> findAll();

    Optional<Quiz> findById(long id);

    long insert(Quiz quiz);

    int update(Quiz quiz);

    int delete(long id);

    List<QuizQuestion> findQuestions(long quizId);

    Optional<QuizQuestion> findQuestion(long questionId);

    long insertQuestion(QuizQuestion question);

    int updateQuestion(QuizQuestion question);

    int deleteQuestion(long questionId);

    int nextQuestionPosition(long quizId);

    int sumQuestionMarks(long quizId);

    void syncTotalMarks(long quizId);

    int countQuestions(long quizId);

    /** Published quizzes inside their availability window that have at least one question. */
    List<Quiz> findUpcoming();

    List<Quiz> findAvailable();

    Optional<Quiz> findAvailableById(long quizId);

    Optional<QuizAttempt> findAttempt(long quizId, long studentId);

    Optional<QuizAttempt> findAttemptById(long attemptId);

    /** Ownership-scoped lookup: a student can never read another student's attempt. */
    Optional<QuizAttempt> findAttemptForStudent(long attemptId, long studentId);

    long insertAttempt(QuizAttempt attempt);

    int markSubmitted(long attemptId, int score, int maxScore, boolean passed);

    void insertAnswers(long attemptId, List<QuizAnswer> answers);

    List<QuizAnswer> findAnswers(long attemptId);

    List<QuizAttempt> findAttemptsForQuiz(long quizId);

    List<QuizAttempt> findAttemptsForStudent(long studentId);

    List<QuizAttempt> findRecentAttempts(int limit);

    List<QuizStat> findQuizStats();

    ClassSummary findClassSummary();

    PerformanceSummary findStudentPerformance(long studentId, boolean releasedOnly);

    boolean hasAttempts(long quizId);

    void lockQuiz(long quizId);

    Map<Long, String> drafts(long attemptId);

    int saveDraft(long attemptId, long questionId, String choice);

    void clearDrafts(long attemptId);

    void updateAward(long attemptId, long questionId, int marks);

    void updateGrade(long attemptId, int score, boolean passed);
}
