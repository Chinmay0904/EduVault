package com.studentrecords.web;

import com.studentrecords.dao.UserDao;
import com.studentrecords.dto.QuestionForm;
import com.studentrecords.dto.QuizForm;
import com.studentrecords.model.AppUser;
import com.studentrecords.model.Program;
import com.studentrecords.model.QuizQuestion;
import com.studentrecords.service.QuizService;
import com.studentrecords.support.AbstractPostgresTest;
import com.studentrecords.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.exception.QuizNotFoundException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class QuizAccessIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private QuizService quizService;
    @Autowired
    private UserDao userDao;

    @BeforeEach
    void cleanQuizzes() {
        jdbcTemplate.update("DELETE FROM quizzes");
    }

    @Test
    @WithMockUser(username = "admin@test.local", roles = "TEACHER")
    @DisplayName("teacher quiz pages render and expose CSV/PDF exports")
    void teacherQuizPagesRender() throws Exception {
        long quizId = publishedQuiz();

        mockMvc.perform(get("/teacher/quizzes"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Data Structures")))
                .andExpect(content().string(containsString("Assessment library")));

        mockMvc.perform(get("/teacher/quizzes/" + quizId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Questions")))
                .andExpect(content().string(containsString("Student attempts")));

        mockMvc.perform(get("/teacher/analytics"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Performance overview")));

        mockMvc.perform(get("/teacher/quizzes/" + quizId + "/results.csv"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"));

        mockMvc.perform(get("/teacher/quizzes/" + quizId + "/results.pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));
    }

    @Test
    @DisplayName("a student sees only their own attempt and answers stay hidden until release")
    void studentAttemptIsOwnedAndResultsStayHidden() throws Exception {
        long quizId = publishedQuiz();
        long questionId = quizService.questions(quizId).get(0).getId();
        long studentOne = studentWithAccount("quiz.one@students.example.edu");
        long studentTwo = studentWithAccount("quiz.two@students.example.edu");

        String attemptUrl = mockMvc.perform(post("/student/quizzes/" + quizId + "/start")
                        .with(csrf())
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .user("quiz.one@students.example.edu").roles("STUDENT")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/student/attempts/*"))
                .andReturn().getResponse().getRedirectedUrl();
        long attemptId = Long.parseLong(attemptUrl.substring(attemptUrl.lastIndexOf('/') + 1));

        mockMvc.perform(get("/student/attempts/" + attemptId)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .user("quiz.one@students.example.edu").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Data Structures")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Correct answer"))));

        mockMvc.perform(post("/student/attempts/" + attemptId + "/submit")
                        .with(csrf())
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .user("quiz.one@students.example.edu").roles("STUDENT"))
                        .param("q_" + questionId, "A"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/student/results/" + attemptId)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .user("quiz.one@students.example.edu").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Results pending release")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Correct answer"))));

        mockMvc.perform(get("/student/results/" + attemptId)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .user("quiz.two@students.example.edu").roles("STUDENT")))
                .andExpect(status().isNotFound());

        quizService.setResultsReleased(quizId, true);

        mockMvc.perform(get("/student/results/" + attemptId)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .user("quiz.one@students.example.edu").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Question feedback")))
                .andExpect(content().string(containsString("Correct")));

        assertThat(studentOne).isNotEqualTo(studentTwo);
    }

    @Test
    void draftsSurviveRefreshAndOnlyReleasedGradesAffectPerformance() {
        long quiz = publishedQuiz();
        long student = studentWithAccount("draft@example.edu");
        long question = quizService.questions(quiz).getFirst().getId();
        var attempt = quizService.startAttempt(quiz, student);
        long id = attempt.getId();
        assertThat(quizService.saveDraft(id, student, question, "A")).isTrue();
        assertThat(quizService.startAttempt(quiz, student).getId()).isEqualTo(id);
        assertThat(quizService.drafts(id, student)).containsEntry(question, "A");
        quizService.submitAttempt(id, student, Map.of());
        assertThat(quizService.submitAttempt(id, student, Map.of(question, "B")).getScore()).isEqualTo(2);
        assertThat(quizService.performance(student).isHasResults()).isFalse();
        assertThatThrownBy(() -> quizService.grade(id, Map.of("marks_" + question, "3")))
                .isInstanceOf(BusinessValidationException.class);
        quizService.grade(id, Map.of("marks_" + question, "1"));
        quizService.setResultsReleased(quiz, true);
        assertThat(quizService.performance(student).getAveragePercent()).isEqualTo(50);
        assertThat(quizService.saveDraft(id, student, question, "B")).isFalse();
    }

    @Test
    void lateChoicesCannotReplaceSavedAnswers() {
        long quiz = publishedQuiz();
        long student = studentWithAccount("timeout@example.edu");
        long question = quizService.questions(quiz).getFirst().getId();
        long id = quizService.startAttempt(quiz, student).getId();
        quizService.saveDraft(id, student, question, "B");
        jdbcTemplate.update("UPDATE quiz_attempts SET deadline_at=now()-interval '1 hour' WHERE id=?", id);
        assertThat(quizService.saveDraft(id, student, question, "A")).isFalse();
        assertThat(quizService.submitAttempt(id, student, Map.of(question, "A")).getScore()).isZero();
    }

    @Test
    void concurrentStartsShareOneAttemptAndQuestionsStayFixed() throws Exception {
        long quiz = publishedQuiz();
        long student = studentWithAccount("parallel@example.edu");
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> quizService.startAttempt(quiz, student));
            var second = pool.submit(() -> quizService.startAttempt(quiz, student));
            assertThat(first.get().getId()).isEqualTo(second.get().getId());
        }
        long question = quizService.questions(quiz).getFirst().getId();
        assertThatThrownBy(() -> quizService.deleteQuestion(quiz, question))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void scheduleIsVisibleButCannotBeStartedEarly() {
        long quiz = publishedQuiz();
        jdbcTemplate.update("UPDATE quizzes SET opens_at=now()+interval '1 day' WHERE id=?", quiz);
        assertThat(quizService.upcomingQuizzes()).hasSize(1);
        assertThat(quizService.availableQuizzes()).isEmpty();
        assertThatThrownBy(() -> quizService.startAttempt(quiz, 1))
                .isInstanceOf(QuizNotFoundException.class);
    }

    private long publishedQuiz() {
        QuizForm form = new QuizForm();
        form.setTitle("Data Structures");
        form.setDescription("Unit 2 check");
        form.setDurationMinutes(30);
        form.setPassingScore(1);
        form.setStatus("DRAFT");
        long quizId = quizService.createQuiz(form, "admin@test.local");

        QuestionForm question = new QuestionForm();
        question.setPrompt("Which structure is FIFO?");
        question.setOptionA("Queue");
        question.setOptionB("Stack");
        question.setOptionC("Tree");
        question.setOptionD("Graph");
        question.setCorrectOption("A");
        question.setMarks(2);
        quizService.addQuestion(quizId, question);
        quizService.publish(quizId);
        return quizId;
    }

    private long studentWithAccount(String email) {
        Program program = anyProgram();
        long studentId = studentDao.insert(TestFixtures.student("STU-" + email.hashCode(), email, program.getId()));
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setPasswordHash("not-used-in-this-test");
        user.setFullName("Quiz Student");
        user.setRole("ROLE_STUDENT");
        user.setStudentId(studentId);
        user.setEnabled(true);
        userDao.insert(user);
        return studentId;
    }
}
