package com.studentrecords.service;

import com.studentrecords.dao.QuizDao;
import com.studentrecords.dao.UserDao;
import com.studentrecords.dto.QuizForm;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.exception.QuizAttemptNotFoundException;
import com.studentrecords.model.Quiz;
import com.studentrecords.model.QuizAnswer;
import com.studentrecords.model.QuizAttempt;
import com.studentrecords.model.QuizQuestion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuizServiceTest {

    @Mock
    private QuizDao quizDao;
    @Mock
    private UserDao userDao;
    @InjectMocks
    private QuizService quizService;

    @Test
    void gradesOnlyCorrectSelectionsAndStoresFeedback() {
        Quiz quiz = quiz(5L, 2);
        QuizAttempt attempt = attempt(9L, 5L, 7L);
        when(quizDao.findAttemptForStudent(9L, 7L)).thenReturn(Optional.of(attempt));
        when(quizDao.findById(5L)).thenReturn(Optional.of(quiz));
        when(quizDao.findQuestions(5L)).thenReturn(List.of(
                question(1L, "A", 2), question(2L, "B", 2)));
        when(quizDao.markSubmitted(9L, 2, 4, true)).thenReturn(1);

        quizService.submitAttempt(9L, 7L, Map.of(1L, "A", 2L, "C"));

        verify(quizDao).markSubmitted(9L, 2, 4, true);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<QuizAnswer>> captor = ArgumentCaptor.forClass(List.class);
        verify(quizDao).insertAnswers(eq(9L), captor.capture());
        assertThat(captor.getValue()).hasSize(2);
        assertThat(captor.getValue().get(0).isCorrect()).isTrue();
        assertThat(captor.getValue().get(0).getMarksAwarded()).isEqualTo(2);
        assertThat(captor.getValue().get(1).isCorrect()).isFalse();
        assertThat(captor.getValue().get(1).getMarksAwarded()).isZero();
    }

    @Test
    void scoresUnansweredQuestionsAsWrong() {
        Quiz quiz = quiz(5L, 2);
        QuizAttempt attempt = attempt(9L, 5L, 7L);
        when(quizDao.findAttemptForStudent(9L, 7L)).thenReturn(Optional.of(attempt));
        when(quizDao.findById(5L)).thenReturn(Optional.of(quiz));
        when(quizDao.findQuestions(5L)).thenReturn(List.of(question(1L, "A", 2)));
        when(quizDao.markSubmitted(9L, 0, 2, false)).thenReturn(1);

        quizService.submitAttempt(9L, 7L, Map.of());

        verify(quizDao).markSubmitted(9L, 0, 2, false);
    }

    @Test
    void cannotSubmitAnotherStudentsAttempt() {
        when(quizDao.findAttemptForStudent(9L, 8L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> quizService.submitAttempt(9L, 8L, Map.of()))
                .isInstanceOf(QuizAttemptNotFoundException.class);
        verify(quizDao, never()).markSubmitted(any(Long.class), any(Integer.class), any(Integer.class), any(Boolean.class));
    }

    @Test
    void startingAnAttemptFixesTheServerDeadlineAndMaxScore() {
        Quiz quiz = quiz(5L, 2);
        when(quizDao.findAvailableById(5L)).thenReturn(Optional.of(quiz));
        when(quizDao.findAttempt(5L, 7L)).thenReturn(Optional.empty());
        when(quizDao.sumQuestionMarks(5L)).thenReturn(4);
        when(quizDao.insertAttempt(any(QuizAttempt.class))).thenReturn(10L);

        LocalDateTime before = LocalDateTime.now();
        QuizAttempt attempt = quizService.startAttempt(5L, 7L);

        assertThat(attempt.getId()).isEqualTo(10L);
        assertThat(attempt.getMaxScore()).isEqualTo(4);
        assertThat(attempt.getDeadlineAt()).isAfter(before.plusMinutes(29));
        assertThat(attempt.getDeadlineAt()).isBefore(before.plusMinutes(31));
    }

    @Test
    void cannotCreateAPublishedQuizWithoutQuestions() {
        QuizForm form = new QuizForm();
        form.setTitle("Unit test");
        form.setDurationMinutes(30);
        form.setPassingScore(1);
        form.setStatus("PUBLISHED");

        assertThatThrownBy(() -> quizService.createQuiz(form, "admin@test.local"))
                .isInstanceOf(BusinessValidationException.class)
                .extracting("field").isEqualTo("status");
        verify(quizDao, never()).insert(any(Quiz.class));
    }

    private static Quiz quiz(long id, int passingScore) {
        Quiz quiz = new Quiz();
        quiz.setId(id);
        quiz.setTitle("Data Structures");
        quiz.setStatus("PUBLISHED");
        quiz.setDurationMinutes(30);
        quiz.setTotalMarks(4);
        quiz.setPassingScore(passingScore);
        return quiz;
    }

    private static QuizQuestion question(long id, String correct, int marks) {
        QuizQuestion question = new QuizQuestion();
        question.setId(id);
        question.setQuizId(5L);
        question.setCorrectOption(correct);
        question.setMarks(marks);
        return question;
    }

    private static QuizAttempt attempt(long id, long quizId, long studentId) {
        QuizAttempt attempt = new QuizAttempt();
        attempt.setId(id);
        attempt.setQuizId(quizId);
        attempt.setStudentId(studentId);
        attempt.setDeadlineAt(LocalDateTime.now().plusMinutes(20));
        attempt.setMaxScore(4);
        return attempt;
    }
}
