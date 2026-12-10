package com.studentrecords.dao;

import com.studentrecords.model.Department;

import java.util.List;
import java.util.Optional;

public interface DepartmentDao {

    List<Department> findAll();

    Optional<Department> findById(long id);

    long countAll();
}
