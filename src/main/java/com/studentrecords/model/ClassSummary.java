package com.studentrecords.model;

/** Class-wide quiz participation and performance. */
public class ClassSummary {

    private final long publishedQuizzes;
    private final long totalAttempts;
    private final int averagePercent;
    private final int passRate;
    private final long failedAttempts;

    public ClassSummary(long publishedQuizzes, long totalAttempts, int averagePercent, int passRate,
                        long failedAttempts) {
        this.publishedQuizzes = publishedQuizzes;
        this.totalAttempts = totalAttempts;
        this.averagePercent = averagePercent;
        this.passRate = passRate;
        this.failedAttempts = failedAttempts;
    }

    public long getPublishedQuizzes() {
        return publishedQuizzes;
    }

    public long getTotalAttempts() {
        return totalAttempts;
    }

    public int getAveragePercent() {
        return averagePercent;
    }

    public int getPassRate() {
        return passRate;
    }

    public long getFailedAttempts() {
        return failedAttempts;
    }
}
