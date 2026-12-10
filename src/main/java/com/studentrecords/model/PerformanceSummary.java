package com.studentrecords.model;

/** Submitted-quiz performance for one student. */
public class PerformanceSummary {

    private final int attempts;
    private final int averagePercent;
    private final int passed;
    private final int failed;
    private final int bestPercent;

    public PerformanceSummary(int attempts, int averagePercent, int passed, int failed, int bestPercent) {
        this.attempts = attempts;
        this.averagePercent = averagePercent;
        this.passed = passed;
        this.failed = failed;
        this.bestPercent = bestPercent;
    }

    public static PerformanceSummary empty() {
        return new PerformanceSummary(0, 0, 0, 0, 0);
    }

    public int getAttempts() {
        return attempts;
    }

    public int getAveragePercent() {
        return averagePercent;
    }

    public int getPassed() {
        return passed;
    }

    public int getFailed() {
        return failed;
    }

    public int getBestPercent() {
        return bestPercent;
    }

    public int getPassRate() {
        return attempts == 0 ? 0 : (int) Math.round(passed * 100.0 / attempts);
    }

    public boolean isHasResults() {
        return attempts > 0;
    }
}
