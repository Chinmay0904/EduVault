package com.studentrecords.support;

import com.studentrecords.dao.DepartmentDao;
import com.studentrecords.dao.ProgramDao;
import com.studentrecords.dao.StudentDao;
import com.studentrecords.model.Department;
import com.studentrecords.model.Program;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Boots the application against a real PostgreSQL 16 instance.
 *
 * <p>By default Testcontainers starts a throw-away PostgreSQL container. On hosts where
 * Testcontainers cannot reach the Docker daemon (for example Docker Desktop installations
 * that only expose the {@code dockerDesktopLinuxEngine} pipe), point the suite at any
 * PostgreSQL database instead:</p>
 *
 * <pre>
 * TEST_DB_URL=jdbc:postgresql://localhost:55432/studentrecords_test \
 * TEST_DB_USER=student_admin TEST_DB_PASSWORD=... ./mvnw test
 * </pre>
 *
 * <p>Either way Flyway runs the production migrations and the tests execute real SQL.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractPostgresTest {

    private static final String EXTERNAL_URL = System.getenv("TEST_DB_URL");
    private static final String EXTERNAL_USER = System.getenv().getOrDefault("TEST_DB_USER", "student_admin");
    private static final String EXTERNAL_PASSWORD = System.getenv().getOrDefault("TEST_DB_PASSWORD", "");

    private static final PostgreSQLContainer<?> POSTGRES;

    static {
        if (EXTERNAL_URL == null || EXTERNAL_URL.isBlank()) {
            POSTGRES = new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"))
                    .withDatabaseName("studentrecords")
                    .withUsername("test")
                    .withPassword("test");
            POSTGRES.start();
        } else {
            POSTGRES = null;
        }
    }

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        if (POSTGRES != null) {
            registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
            registry.add("spring.datasource.username", POSTGRES::getUsername);
            registry.add("spring.datasource.password", POSTGRES::getPassword);
        } else {
            registry.add("spring.datasource.url", () -> EXTERNAL_URL);
            registry.add("spring.datasource.username", () -> EXTERNAL_USER);
            registry.add("spring.datasource.password", () -> EXTERNAL_PASSWORD);
        }
    }

    @Autowired
    protected StudentDao studentDao;
    @Autowired
    protected ProgramDao programDao;
    @Autowired
    protected DepartmentDao departmentDao;
    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanStudents() {
        jdbcTemplate.update("DELETE FROM students");
    }

    protected Program anyProgram() {
        return programDao.findAll().get(0);
    }

    protected Department departmentOf(Program program) {
        return departmentDao.findById(program.getDepartmentId()).orElseThrow();
    }
}
