package com.studentrecords.dao;

import com.studentrecords.model.DashboardStats;
import com.studentrecords.model.LabeledCount;

import java.util.List;

public interface DashboardDao {

    DashboardStats loadStats();

    List<LabeledCount> countStudentsByDepartment();

    List<LabeledCount> countStudentsByStatus();
}
