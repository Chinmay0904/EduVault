package com.studentrecords.model;

import java.time.LocalDateTime;

/** A student's timed attempt at one quiz. */
public class QuizAttempt {

    private Long id;
    private Long quizId;
    private String quizTitle;
    private String quizStatus;
    private int quizDurationMinutes;
    private int quizTotalMarks;
    private int passingScore;
    private boolean resultsReleased;

    private Long studentId;
    private String studentName;
    private String studentEmail;
    private String registrationNumber;

    private LocalDateTime startedAt;
    private LocalDateTime deadlineAt;
    private LocalDateTime submittedAt;

    private Integer score;
    private int maxScore;
    private Boolean passed;

    public boolean isSubmitted() {
        return submittedAt != null;
    }

    public boolean isExpired() {
        return !isSubmitted() && LocalDateTime.now().isAfter(deadlineAt);
    }

    public int getPercentage() {
        if (score == null || maxScore <= 0) {
            return 0;
        }
        return (int) Math.round(score * 100.0 / maxScore);
    }

    public String getStatusLabel() {
        if (isSubmitted()) {
            return passed != null && passed ? "Passed" : "Failed";
        }
        return isExpired() ? "Expired" : "In progress";
    }

    public String getStatusCssClass() {
        if (isSubmitted()) {
            return passed != null && passed ? "status-active" : "status-suspended";
        }
        return isExpired() ? "status-inactive" : "status-graduated";
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getQuizId() {
        return quizId;
    }

    public void setQuizId(Long quizId) {
        this.quizId = quizId;
    }

    public String getQuizTitle() {
        return quizTitle;
    }

    public void setQuizTitle(String quizTitle) {
        this.quizTitle = quizTitle;
    }

    public String getQuizStatus() {
        return quizStatus;
    }

    public void setQuizStatus(String quizStatus) {
        this.quizStatus = quizStatus;
    }

    public int getQuizDurationMinutes() {
        return quizDurationMinutes;
    }

    public void setQuizDurationMinutes(int quizDurationMinutes) {
        this.quizDurationMinutes = quizDurationMinutes;
    }

    public int getQuizTotalMarks() {
        return quizTotalMarks;
    }

    public void setQuizTotalMarks(int quizTotalMarks) {
        this.quizTotalMarks = quizTotalMarks;
    }

    public int getPassingScore() {
        return passingScore;
    }

    public void setPassingScore(int passingScore) {
        this.passingScore = passingScore;
    }

    public boolean isResultsReleased() {
        return resultsReleased;
    }

    public void setResultsReleased(boolean resultsReleased) {
        this.resultsReleased = resultsReleased;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public String getStudentEmail() {
        return studentEmail;
    }

    public void setStudentEmail(String studentEmail) {
        this.studentEmail = studentEmail;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getDeadlineAt() {
        return deadlineAt;
    }

    public void setDeadlineAt(LocalDateTime deadlineAt) {
        this.deadlineAt = deadlineAt;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }

    public int getMaxScore() {
        return maxScore;
    }

    public void setMaxScore(int maxScore) {
        this.maxScore = maxScore;
    }

    public Boolean getPassed() {
        return passed;
    }

    public void setPassed(Boolean passed) {
        this.passed = passed;
    }
}
