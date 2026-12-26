package com.studentrecords.dao;

import com.studentrecords.dto.PageResult;
import com.studentrecords.dto.StudentFilter;
import com.studentrecords.model.Student;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Persistence contract for student records. All SQL for this aggregate lives in the
 * implementation; callers only deal with domain objects.
 */
public interface StudentDao {

    /** Inserts a student and returns the generated primary key. */
    long insert(Student student);

    /** Next unique self-registration number, formatted STU-YYYY-#### by the DAO. */
    String nextRegistrationNumber(int year);

    /** Bulk insert used by the demo data seeder (JDBC batching). */
    void insertBatch(List<Student> students);

    List<Student> matchImport(List<String> registrations, List<String> emails);

    void updateBatch(List<Student> students);

    Optional<Student> findById(long id);

    Optional<Student> findByRegistrationNumber(String registrationNumber);

    Optional<Student> findByEmail(String email);

    /** @return number of updated rows (0 when the record disappeared) */
    int update(Student student);

    int deleteById(long id);

    /** Activates, deactivates or otherwise changes enrolment status. */
    int updateStatus(long id, com.studentrecords.model.StudentStatus status);

    /** Student self-service update of contact details only. */
    int updateContactDetails(long id, String phone, String addressLine1,
                             String city, String state, String postalCode);

    /** One page of results plus the total row count for the same filters. */
    PageResult<Student> search(StudentFilter filter);

    /** Total rows matching the filters; exposed for tests and the CSV header. */
    long count(StudentFilter filter);

    /** Filtered rows used by the CSV export, capped to protect memory. */
    default List<Student> findForExport(StudentFilter filter, int maxRows) {
        try (var rows = streamForExport(filter, maxRows)) {
            return rows.toList();
        }
    }

    /** Consume inside a read transaction and close the cursor with try-with-resources. */
    java.util.stream.Stream<Student> streamForExport(StudentFilter filter, int maxRows);

    List<Student> findRecentlyAdded(int limit);

    Set<String> findAcademicYears();

    long countAll();

    /** EXPLAIN (ANALYZE, BUFFERS) output for the search query - benchmark utility only. */
    List<String> explainSearchPlan(StudentFilter filter);
}
