package com.studentrecords.dao;

import com.studentrecords.model.DashboardStats;
import com.studentrecords.model.Program;
import com.studentrecords.model.StudentStatus;
import com.studentrecords.support.AbstractPostgresTest;
import com.studentrecords.support.TestFixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class DashboardDaoIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private DashboardDao dashboardDao;

    @Test
    @DisplayName("counters and distributions come from the database")
    void aggregatesRealRows() {
        Program program = anyProgram();
        studentDao.insert(TestFixtures.student("SR-D-0001", "d1@students.example.edu", program.getId()));
        studentDao.insert(TestFixtures.student("SR-D-0002", "d2@students.example.edu", program.getId()));
        studentDao.insert(TestFixtures.student("SR-D-0003", "d3@students.example.edu", program.getId(),
                StudentStatus.INACTIVE, "2024-2025", 3, "Ines", "Petrova"));
        studentDao.insert(TestFixtures.student("SR-D-0004", "d4@students.example.edu", program.getId(),
                StudentStatus.GRADUATED, "2021-2022", 8, "Tomas", "Varga"));

        DashboardStats stats = dashboardDao.loadStats();

        assertThat(stats.totalStudents()).isEqualTo(4);
        assertThat(stats.activeStudents()).isEqualTo(2);
        assertThat(stats.inactiveStudents()).isEqualTo(1);
        assertThat(stats.graduatedStudents()).isEqualTo(1);
        assertThat(stats.suspendedStudents()).isZero();
        assertThat(stats.totalDepartments()).isEqualTo(1);
        assertThat(stats.totalPrograms()).isEqualTo(4);

        var byDepartment = dashboardDao.countStudentsByDepartment();
        assertThat(byDepartment).isNotEmpty();
        assertThat(byDepartment.stream().mapToLong(c -> c.value()).sum()).isEqualTo(4);

        var byStatus = dashboardDao.countStudentsByStatus();
        assertThat(byStatus).extracting(c -> c.label())
                .containsExactlyInAnyOrder("ACTIVE", "INACTIVE", "GRADUATED");
    }
}
