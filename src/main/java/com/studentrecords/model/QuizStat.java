package com.studentrecords.model;

/** Aggregated class performance for one quiz. */
public class QuizStat {

    private final long quizId;
    private final String title;
    private final String status;
    private final int attempts;
    private final int averagePercent;
    private final int passRate;

    public QuizStat(long quizId, String title, String status, int attempts, int averagePercent, int passRate) {
        this.quizId = quizId;
        this.title = title;
        this.status = status;
        this.attempts = attempts;
        this.averagePercent = averagePercent;
        this.passRate = passRate;
    }

    public long getQuizId() {
        return quizId;
    }

    public String getTitle() {
        return title;
    }

    public String getStatus() {
        return status;
    }

    public String getStatusLabel() {
        return switch (status == null ? "DRAFT" : status) {
            case "PUBLISHED" -> "Published";
            case "CLOSED" -> "Closed";
            default -> "Draft";
        };
    }

    public int getAttempts() {
        return attempts;
    }

    public int getAveragePercent() {
        return averagePercent;
    }

    public int getPassRate() {
        return passRate;
    }
}
