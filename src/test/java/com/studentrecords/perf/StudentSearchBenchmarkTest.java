package com.studentrecords.perf;

import com.studentrecords.dto.StudentFilter;
import com.studentrecords.model.Program;
import com.studentrecords.model.Student;
import com.studentrecords.model.StudentStatus;
import com.studentrecords.support.AbstractPostgresTest;
import com.studentrecords.support.TestFixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Loads 5,000 synthetic students and measures the retrieval paths.
 * Run with {@code ./mvnw -Pperf test -Dtest=StudentSearchBenchmarkTest}.
 */
@Tag("perf")
class StudentSearchBenchmarkTest extends AbstractPostgresTest {

    private static final int DATASET_SIZE = 5000;
    private static final int WARMUP = 5;
    private static final int ITERATIONS = 25;

    @Test
    @DisplayName("paged search stays fast across a 5,000 row dataset")
    void pagedSearchOnLargeDataset() {
        Program program = anyProgram();
        long loadStart = System.currentTimeMillis();
        seed(DATASET_SIZE, program);
        System.out.printf("Seeded %,d students in %d ms%n", DATASET_SIZE, System.currentTimeMillis() - loadStart);
        assertThat(studentDao.countAll()).isEqualTo(DATASET_SIZE);

        double plain = medianOf(() -> {
            StudentFilter filter = new StudentFilter();
            filter.setPage(1);
            filter.normalize();
            studentDao.search(filter);
        });

        double filtered = medianOf(() -> {
            StudentFilter filter = new StudentFilter();
            filter.setDepartmentId(program.getDepartmentId());
            filter.setAcademicYear("2024-2025");
            filter.setSemester(3);
            filter.normalize();
            studentDao.search(filter);
        });

        double deepPage = medianOf(() -> {
            StudentFilter filter = new StudentFilter();
            filter.setPage(200);
            filter.setSize(20);
            filter.normalize();
            studentDao.search(filter);
        });

        System.out.printf("5,000 rows - default page median %.2f ms, filtered median %.2f ms, deep page median %.2f ms%n",
                plain, filtered, deepPage);

        studentDao.explainSearchPlan(filterFor(program)).forEach(line -> System.out.println("PLAN " + line));

        assertThat(plain).isLessThan(250.0);
        assertThat(filtered).isLessThan(250.0);
        assertThat(deepPage).isLessThan(300.0);
    }

    private StudentFilter filterFor(Program program) {
        StudentFilter filter = new StudentFilter();
        filter.setDepartmentId(program.getDepartmentId());
        filter.setAcademicYear("2024-2025");
        filter.setSemester(3);
        filter.normalize();
        return filter;
    }

    private void seed(int size, Program program) {
        List<Student> batch = new ArrayList<>(500);
        for (int i = 0; i < size; i++) {
            StudentStatus status = switch (i % 10) {
                case 0, 1, 2, 3, 4, 5, 6 -> StudentStatus.ACTIVE;
                case 7, 8 -> StudentStatus.INACTIVE;
                default -> i % 2 == 0 ? StudentStatus.GRADUATED : StudentStatus.SUSPENDED;
            };
            batch.add(TestFixtures.student("SR-B-%05d".formatted(i),
                    "bench.student%d@students.example.edu".formatted(i), program.getId(), status,
                    "2024-2025", 3, "Bench" + i, "Student"));
            if (batch.size() == 500) {
                studentDao.insertBatch(batch);
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            studentDao.insertBatch(batch);
        }
    }

    private double medianOf(Runnable operation) {
        for (int i = 0; i < WARMUP; i++) {
            operation.run();
        }
        double[] samples = new double[ITERATIONS];
        for (int i = 0; i < ITERATIONS; i++) {
            long start = System.nanoTime();
            operation.run();
            samples[i] = (System.nanoTime() - start) / 1_000_000.0;
        }
        Arrays.sort(samples);
        return samples[samples.length / 2];
    }
}
