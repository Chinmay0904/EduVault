package com.studentrecords.service;

import com.studentrecords.dao.DashboardDao;
import com.studentrecords.dao.StudentDao;
import com.studentrecords.model.ChartBar;
import com.studentrecords.model.DashboardStats;
import com.studentrecords.model.DashboardView;
import com.studentrecords.model.LabeledCount;
import com.studentrecords.model.Student;
import com.studentrecords.model.StudentStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Builds the dashboard from live aggregate queries (no hardcoded statistics). */
@Service
public class DashboardService {

    private static final int RECENT_STUDENT_LIMIT = 6;

    private final DashboardDao dashboardDao;
    private final StudentDao studentDao;

    public DashboardService(DashboardDao dashboardDao, StudentDao studentDao) {
        this.dashboardDao = dashboardDao;
        this.studentDao = studentDao;
    }

    @Transactional(readOnly = true)
    public DashboardView load() {
        DashboardStats stats = dashboardDao.loadStats();
        List<Student> recent = studentDao.findRecentlyAdded(RECENT_STUDENT_LIMIT);
        return new DashboardView(stats, departmentBars(dashboardDao.countStudentsByDepartment()),
                statusBars(dashboardDao.countStudentsByStatus()), recent);
    }

    private List<ChartBar> departmentBars(List<LabeledCount> counts) {
        long max = counts.stream().mapToLong(LabeledCount::value).max().orElse(0);
        List<ChartBar> bars = new ArrayList<>(counts.size());
        for (LabeledCount count : counts) {
            bars.add(ChartBar.of(count.label(), count.value(), max, "primary"));
        }
        return bars;
    }

    private List<ChartBar> statusBars(List<LabeledCount> counts) {
        long max = counts.stream().mapToLong(LabeledCount::value).max().orElse(0);
        List<ChartBar> bars = new ArrayList<>();
        for (StudentStatus status : StudentStatus.values()) {
            long value = counts.stream()
                    .filter(count -> status.name().equalsIgnoreCase(count.label()))
                    .mapToLong(LabeledCount::value)
                    .findFirst().orElse(0);
            bars.add(ChartBar.of(status.getLabel(), value, max, status.name().toLowerCase()));
        }
        bars.sort(Comparator.comparingLong(ChartBar::value).reversed());
        return bars;
    }
}
