package com.studentrecords.dao;

import com.studentrecords.model.Program;

import java.util.List;
import java.util.Optional;

public interface ProgramDao {

    /** All programs with their department name, ordered for select boxes. */
    List<Program> findAll();

    List<Program> findActive();

    Optional<Program> findById(long id);

    Optional<Program> findByCode(String programCode);

    long countAll();
}
