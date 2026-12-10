package com.studentrecords.service;

import com.studentrecords.dao.DepartmentDao;
import com.studentrecords.dao.ProgramDao;
import com.studentrecords.model.Department;
import com.studentrecords.model.Program;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Departments and programs used by filters and the student form. */
@Service
public class ReferenceDataService {

    private final DepartmentDao departmentDao;
    private final ProgramDao programDao;

    public ReferenceDataService(DepartmentDao departmentDao, ProgramDao programDao) {
        this.departmentDao = departmentDao;
        this.programDao = programDao;
    }

    @Transactional(readOnly = true)
    public List<Department> departments() {
        return departmentDao.findAll();
    }

    @Transactional(readOnly = true)
    public List<Program> programs() {
        return programDao.findAll();
    }

    @Transactional(readOnly = true)
    public List<Program> activePrograms() {
        return programDao.findActive();
    }
}
