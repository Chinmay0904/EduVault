package com.studentrecords.model;

import java.util.List;

/** Everything the dashboard page renders, assembled from real database queries. */
public record DashboardView(
        DashboardStats stats,
        List<ChartBar> departmentBars,
        List<ChartBar> statusBars,
        List<Student> recentStudents) {
}
