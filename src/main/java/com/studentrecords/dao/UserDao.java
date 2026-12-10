package com.studentrecords.dao;

import com.studentrecords.model.AppUser;

import java.util.Optional;

public interface UserDao {

    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<AppUser> findByStudentId(long studentId);

    long count();

    long insert(AppUser user);

    /** Enables or disables the login linked to a student record (0 when none exists). */
    int setEnabledByStudentId(long studentId, boolean enabled);
}
