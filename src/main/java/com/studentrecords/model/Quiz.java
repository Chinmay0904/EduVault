package com.studentrecords.model;

import java.time.Instant;
import java.time.LocalDateTime;

/** A teacher-authored quiz with an optional availability window. */
public class Quiz {

    private Long id;
    private String title;
    private String description;
    private String instructions;
    private String status = "DRAFT";
    private int durationMinutes = 30;
    private int totalMarks;
    private int passingScore;
    private LocalDateTime opensAt;
    private LocalDateTime closesAt;
    private boolean resultsReleased;
    private Long createdBy;
    private Instant createdAt;
    private Instant updatedAt;

    private int questionCount;
    private int attemptCount;

    public boolean isPublished() {
        return "PUBLISHED".equals(status);
    }

    public boolean isClosed() {
        return "CLOSED".equals(status);
    }

    public boolean isOpenNow() {
        LocalDateTime now = LocalDateTime.now();
        return isPublished()
                && (opensAt == null || !now.isBefore(opensAt))
                && (closesAt == null || now.isBefore(closesAt));
    }

    public boolean isScheduled() {
        return opensAt != null && LocalDateTime.now().isBefore(opensAt);
    }

    public String getStatusLabel() {
        return switch (status == null ? "DRAFT" : status) {
            case "PUBLISHED" -> isScheduled() ? "Upcoming" : isOpenNow() ? "Available" : "Closed";
            case "CLOSED" -> "Closed";
            default -> "Draft";
        };
    }

    public String getStatusCssClass() {
        return switch (status == null ? "DRAFT" : status) {
            case "PUBLISHED" -> "status-active";
            case "CLOSED" -> "status-inactive";
            default -> "status-graduated";
        };
    }

    public int getPassPercent() {
        return totalMarks <= 0 ? 0 : (int) Math.round(passingScore * 100.0 / totalMarks);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getInstructions() {
        return instructions;
    }

    public void setInstructions(String instructions) {
        this.instructions = instructions;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(int durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public int getTotalMarks() {
        return totalMarks;
    }

    public void setTotalMarks(int totalMarks) {
        this.totalMarks = totalMarks;
    }

    public int getPassingScore() {
        return passingScore;
    }

    public void setPassingScore(int passingScore) {
        this.passingScore = passingScore;
    }

    public LocalDateTime getOpensAt() {
        return opensAt;
    }

    public void setOpensAt(LocalDateTime opensAt) {
        this.opensAt = opensAt;
    }

    public LocalDateTime getClosesAt() {
        return closesAt;
    }

    public void setClosesAt(LocalDateTime closesAt) {
        this.closesAt = closesAt;
    }

    public boolean isResultsReleased() {
        return resultsReleased;
    }

    public void setResultsReleased(boolean resultsReleased) {
        this.resultsReleased = resultsReleased;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public int getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(int questionCount) {
        this.questionCount = questionCount;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public void setAttemptCount(int attemptCount) {
        this.attemptCount = attemptCount;
    }
}
