package com.studentrecords.service;

import com.studentrecords.dao.DepartmentDao;
import com.studentrecords.dao.StudentDao;
import com.studentrecords.dto.StudentFilter;
import com.studentrecords.model.Department;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Benchmarks the retrieval paths against the seeded dataset and prints median and
 * p95 latency plus the query plan of the flagship search.
 *
 * <p>Run against a seeded database:</p>
 * <pre>
 * ./mvnw spring-boot:run -Dspring-boot.run.arguments="\
 *   --app.benchmark.enabled=true --spring.main.web-application-type=none"
 * </pre>
 */
@Component
@Order(3)
@ConditionalOnProperty(prefix = "app", name = "benchmark.enabled", havingValue = "true")
public class BenchmarkRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BenchmarkRunner.class);
    private static final int WARMUP_ITERATIONS = 10;
    private static final int MEASURED_ITERATIONS = 50;

    private final StudentDao studentDao;
    private final DepartmentDao departmentDao;

    public BenchmarkRunner(StudentDao studentDao, DepartmentDao departmentDao) {
        this.studentDao = studentDao;
        this.departmentDao = departmentDao;
    }

    @Override
    public void run(ApplicationArguments args) {
        long total = studentDao.countAll();
        System.out.println();
        System.out.println("=== Student retrieval benchmark =======================================");
        System.out.printf(Locale.ROOT, "Dataset: %,d students%n", total);
        System.out.printf(Locale.ROOT, "Environment: %s / %s / Java %s / %d CPU cores%n",
                System.getProperty("os.name"), System.getProperty("os.arch"),
                System.getProperty("java.version"), Runtime.getRuntime().availableProcessors());
        System.out.printf(Locale.ROOT, "Iterations: %d warm-up, %d measured%n",
                WARMUP_ITERATIONS, MEASURED_ITERATIONS);
        System.out.println("-----------------------------------------------------------------------");
        System.out.printf(Locale.ROOT, "%-42s %10s %10s %10s%n", "Query", "median ms", "p95 ms", "max ms");

        List<Department> departments = departmentDao.findAll();
        Long departmentId = departments.isEmpty() ? null : departments.get(0).getId();

        measure("Default page (page 1, size 20)", filter -> filter.setPage(1),
                f -> studentDao.search(f));
        measure("Default page (page 2, size 20)", filter -> filter.setPage(2),
                f -> studentDao.search(f));
        measure("Deep page (page 200, size 20)", filter -> filter.setPage(200),
                f -> studentDao.search(f));
        measure("Filter: department", filter -> filter.setDepartmentId(departmentId),
                f -> studentDao.search(f));
        measure("Filter: department + year + semester", filter -> {
            filter.setDepartmentId(departmentId);
            filter.setAcademicYear("2024-2025");
            filter.setSemester(3);
        }, f -> studentDao.search(f));
        measure("Filter: status ACTIVE + page 5", filter -> {
            filter.setStatus("ACTIVE");
            filter.setPage(5);
        }, f -> studentDao.search(f));
        measure("Search: last-name contains 'ri'", filter -> filter.setLastName("ri"),
                f -> studentDao.search(f));
        measure("Search: combined term 'SR-2024'", filter -> filter.setQ("SR-2024"),
                f -> studentDao.search(f));
        measure("Sort: admission date desc, page 3", filter -> {
            filter.setSort("admissionDate");
            filter.setDirection("desc");
            filter.setPage(3);
        }, f -> studentDao.search(f));
        measure("Count only (department filter)", filter -> filter.setDepartmentId(departmentId),
                f -> studentDao.count(f));

        System.out.println("-----------------------------------------------------------------------");
        System.out.println("Query plan for the filtered search:");
        StudentFilter planFilter = new StudentFilter();
        planFilter.setDepartmentId(departmentId);
        planFilter.setAcademicYear("2024-2025");
        planFilter.setSemester(3);
        planFilter.normalize();
        studentDao.explainSearchPlan(planFilter).forEach(line -> System.out.println("  " + line));
        System.out.println("=======================================================================");
        System.out.println();
    }

    private void measure(String label, Consumer<StudentFilter> customizer,
                         Function<StudentFilter, Object> operation) {
        StudentFilter filter = new StudentFilter();
        filter.setSize(20);
        customizer.accept(filter);
        filter.normalize();

        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            operation.apply(filter);
        }
        double[] samples = new double[MEASURED_ITERATIONS];
        for (int i = 0; i < MEASURED_ITERATIONS; i++) {
            long start = System.nanoTime();
            operation.apply(filter);
            samples[i] = (System.nanoTime() - start) / 1_000_000.0;
        }
        Arrays.sort(samples);
        double median = percentile(samples, 50);
        double p95 = percentile(samples, 95);
        double max = samples[samples.length - 1];
        System.out.printf(Locale.ROOT, "%-42s %10.2f %10.2f %10.2f%n", label, median, p95, max);
    }

    private static double percentile(double[] sorted, int percentile) {
        if (sorted.length == 0) {
            return 0;
        }
        int index = (int) Math.ceil(percentile / 100.0 * sorted.length) - 1;
        index = Math.min(Math.max(index, 0), sorted.length - 1);
        return sorted[index];
    }

}
