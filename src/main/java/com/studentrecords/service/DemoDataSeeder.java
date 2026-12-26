package com.studentrecords.service;

import com.studentrecords.config.AppProperties;
import com.studentrecords.dao.ProgramDao;
import com.studentrecords.dao.StudentDao;
import com.studentrecords.model.Program;
import com.studentrecords.model.Student;
import com.studentrecords.model.StudentStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Generates fictional student records for performance work.
 *
 * <p>Enabled only with {@code SEED_DEMO_DATA=true}. Seeding happens once - it is skipped
 * when the students table already contains records - so application restarts never
 * re-generate data. All names, addresses and contacts are synthetic.</p>
 */
@Component
@Order(2)
@org.springframework.context.annotation.Profile("!prod")
@ConditionalOnProperty(prefix = "app", name = "seed-demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final int BATCH_SIZE = 500;
    private static final long RANDOM_SEED = 20241205L;

    private static final String[] FIRST_NAMES = {
            "Aarav", "Maya", "Liam", "Sofia", "Noah", "Aisha", "Ethan", "Priya", "Lucas", "Zara",
            "Mateo", "Hana", "Omar", "Elena", "Kai", "Nadia", "Diego", "Freya", "Rohan", "Amara",
            "Jonas", "Leila", "Marco", "Ivy", "Samir", "Clara", "Tobias", "Anika", "Felix", "Mira",
            "Arjun", "Beatrice", "Caleb", "Dalia", "Emre", "Fatima", "Gabriel", "Helena", "Ismail", "Jasmine"
    };

    private static final String[] LAST_NAMES = {
            "Rivera", "Okafor", "Lindqvist", "Haddad", "Nakamura", "Silva", "Kowalski", "Mensah",
            "Fernandes", "Petrov", "Alvarez", "Chen", "Ibrahim", "Novak", "Rossi", "Sato",
            "Varga", "Yilmaz", "Dubois", "Andersen", "Bianchi", "Costa", "Duarte", "Eriksen",
            "Fischer", "Garcia", "Hughes", "Jansen", "Kimura", "Larsen"
    };

    private static final String[] CITIES = {
            "Springfield", "Riverton", "Lakeside", "Fairview", "Brookhaven", "Cedar Falls",
            "Maplewood", "Northgate", "Stonebridge", "Westport", "Harborview", "Elmwood"
    };

    private static final String[] STATES = {
            "Northshire", "Eastvale", "Westmere", "Southbridge", "Lakeland", "Highland"
    };

    private static final String[] STREETS = {
            "Maple Street", "Cedar Avenue", "Birch Lane", "Oak Drive", "Willow Court",
            "Pine Road", "Juniper Way", "Aspen Terrace"
    };

    private final StudentDao studentDao;
    private final ProgramDao programDao;
    private final AppProperties properties;
    private boolean generated;

    boolean generatedThisRun() { return generated; }

    public DemoDataSeeder(StudentDao studentDao, ProgramDao programDao, AppProperties properties) {
        this.studentDao = studentDao;
        this.programDao = programDao;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        int target = Math.max(1, properties.getDemoDataSize());
        long existing = studentDao.countAll();
        if (existing > 0) {
            log.info("Demo seeding skipped: {} student records already present (target was {})", existing, target);
            return;
        }
        List<Program> programs = programDao.findActive();
        if (programs.isEmpty()) {
            log.warn("Demo seeding skipped: no active programs were found");
            return;
        }

        Random random = new Random(RANDOM_SEED);
        List<Student> batch = new ArrayList<>(BATCH_SIZE);
        long started = System.currentTimeMillis();
        for (int i = 0; i < target; i++) {
            batch.add(buildStudent(i + 1, programs.get(random.nextInt(programs.size())), random));
            if (batch.size() == BATCH_SIZE) {
                studentDao.insertBatch(batch);
                log.info("Seeded {} of {} demo students", i + 1, target);
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            studentDao.insertBatch(batch);
        }
        generated = true;
        log.info("Demo data ready: {} students generated in {} ms", target, System.currentTimeMillis() - started);
    }

    private Student buildStudent(int sequence, Program program, Random random) {
        String firstName = FIRST_NAMES[random.nextInt(FIRST_NAMES.length)];
        String lastName = LAST_NAMES[random.nextInt(LAST_NAMES.length)];

        int admissionYearOffset = random.nextInt(5); // admitted within the last five academic years
        LocalDate admissionDate = LocalDate.now()
                .minusYears(admissionYearOffset)
                .minusDays(random.nextInt(300));
        int academicStart = admissionDate.getMonthValue() >= 8 ? admissionDate.getYear() : admissionDate.getYear() - 1;

        LocalDate dateOfBirth = admissionDate.minusYears(18 + random.nextInt(8)).minusDays(random.nextInt(300));
        int semesters = 1 + admissionYearOffset * 2 + (admissionDate.getMonthValue() >= 8 ? 1 : 0);
        int semester = Math.min(8, Math.max(1, semesters));

        Student student = new Student();
        student.setRegistrationNumber("SR-%d-%05d".formatted(academicStart, sequence));
        student.setFirstName(firstName);
        student.setLastName(lastName);
        student.setEmail("%s.%s%d@students.example.edu".formatted(
                firstName.toLowerCase(), lastName.toLowerCase(), sequence));
        student.setPhone("+1 555 %04d".formatted(sequence % 10000));
        student.setDateOfBirth(dateOfBirth);
        student.setProgramId(program.getId());
        student.setAcademicYear(academicStart + "-" + (academicStart + 1));
        student.setSemester(semester);
        student.setAdmissionDate(admissionDate);
        student.setStatus(pickStatus(random));
        student.setAddressLine1((100 + random.nextInt(8900)) + " " + STREETS[random.nextInt(STREETS.length)]);
        student.setCity(CITIES[random.nextInt(CITIES.length)]);
        student.setState(STATES[random.nextInt(STATES.length)]);
        student.setPostalCode("%05d".formatted(10000 + random.nextInt(89999)));
        return student;
    }

    private StudentStatus pickStatus(Random random) {
        int roll = random.nextInt(100);
        if (roll < 70) {
            return StudentStatus.ACTIVE;
        }
        if (roll < 82) {
            return StudentStatus.INACTIVE;
        }
        if (roll < 94) {
            return StudentStatus.GRADUATED;
        }
        return StudentStatus.SUSPENDED;
    }
}
