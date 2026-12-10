package com.studentrecords.dto;

import com.studentrecords.model.Quiz;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** Teacher form for creating and editing a quiz. */
public class QuizForm {

    @NotBlank(message = "Enter a quiz title.")
    @Size(max = 160, message = "Title must be at most 160 characters.")
    private String title;

    @Size(max = 1000, message = "Description must be at most 1000 characters.")
    private String description;

    @Size(max = 1000, message = "Instructions must be at most 1000 characters.")
    private String instructions;

    @NotNull(message = "Enter a time limit.")
    @Min(value = 1, message = "Time limit must be at least 1 minute.")
    @Max(value = 240, message = "Time limit must be at most 240 minutes.")
    private Integer durationMinutes = 30;

    @NotNull(message = "Enter the passing score.")
    @Min(value = 0, message = "Passing score cannot be negative.")
    private Integer passingScore = 0;

    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime opensAt;

    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime closesAt;

    @NotBlank(message = "Choose a status.")
    @Pattern(regexp = "^(DRAFT|PUBLISHED|CLOSED)$", message = "Choose Draft, Published or Closed.")
    private String status = "DRAFT";

    private boolean resultsReleased;

    public QuizForm() {
    }

    public QuizForm(Quiz quiz) {
        this.title = quiz.getTitle();
        this.description = quiz.getDescription();
        this.instructions = quiz.getInstructions();
        this.durationMinutes = quiz.getDurationMinutes();
        this.passingScore = quiz.getPassingScore();
        this.opensAt = quiz.getOpensAt();
        this.closesAt = quiz.getClosesAt();
        this.status = quiz.getStatus();
        this.resultsReleased = quiz.isResultsReleased();
    }

    public void applyTo(Quiz quiz) {
        quiz.setTitle(title == null ? null : title.trim());
        quiz.setDescription(trimToNull(description));
        quiz.setInstructions(trimToNull(instructions));
        quiz.setDurationMinutes(durationMinutes == null ? 30 : durationMinutes);
        quiz.setPassingScore(passingScore == null ? 0 : passingScore);
        quiz.setOpensAt(opensAt);
        quiz.setClosesAt(closesAt);
        quiz.setStatus(status == null ? "DRAFT" : status.toUpperCase());
        quiz.setResultsReleased(resultsReleased);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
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

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public Integer getPassingScore() {
        return passingScore;
    }

    public void setPassingScore(Integer passingScore) {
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isResultsReleased() {
        return resultsReleased;
    }

    public void setResultsReleased(boolean resultsReleased) {
        this.resultsReleased = resultsReleased;
    }
}
