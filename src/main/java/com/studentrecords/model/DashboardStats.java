package com.studentrecords.model;

/** Aggregated counters rendered on the dashboard. */
public record DashboardStats(
        long totalStudents,
        long activeStudents,
        long inactiveStudents,
        long graduatedStudents,
        long suspendedStudents,
        long totalDepartments,
        long totalPrograms) {
}
