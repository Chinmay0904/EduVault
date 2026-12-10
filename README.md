# EduVault

**A student records and quiz engine written in Java.**

Java 21 · Spring Boot 3.5 · Spring MVC · JDBC · PostgreSQL · Thymeleaf · Maven

EduVault is a Java web application for a college. Teachers keep the student
registry and run quizzes. Students sign in, update their profile, take a quiz
and read their result. The server is plain Java: Spring MVC controllers, service
classes, JDBC data access objects and Flyway SQL. There is no ORM.

## The Java part

| Layer | Java classes | What it does |
| --- | --- | --- |
| Entry point | `StudentRecordsApplication` | Starts Spring Boot |
| Web | `controller/` (`@Controller` classes) | Maps URLs, validates forms, picks the view |
| Rules | `service/` | Business rules, grading, CSV and PDF export, demo data |
| Data | `dao/` + `dao/impl/` | SQL through `NamedParameterJdbcTemplate`, no ORM |
| Model | `model/` + `dto/` | Records and form objects |
| Security | `security/`, `config/SecurityConfig` | Login, roles, redirects |
| Errors | `GlobalExceptionHandler` | Friendly pages or RFC 7807 JSON |

- Security: BCrypt passwords, CSRF on every write, roles checked on the server.
- Data rules: the sort column comes from the `SortField` allowlist, and all
  values are bound parameters.
- Migrations: `src/main/resources/db/migration/V1`–`V7`.
- Tests: JUnit 5, Spring Boot Test, Mockito and Testcontainers.

## What it does

**For teachers**

- Dashboard with live counts and charts.
- Add, edit, view and delete student records. The server checks 16 fields.
- Search, filter, sort and page through large lists in SQL.
- Build quizzes with questions, marks, a time limit and a date window.
- Grade attempts, release results and read class analytics.
- Export as CSV or PDF.

**For students**

- Sign up without a teacher. The app makes the record and a number
  (`STU-YYYY-####`).
- Open a personal dashboard with their details, open quizzes and scores.
- See their own profile and change contact details.
- Take a published quiz once, with a server-side timer.
- See results only after the teacher releases them.

Each role has its own start page: teachers land on `/dashboard`, students on
`/student/dashboard`. A student who opens a teacher page goes back to the
student area. The EduVault logo at the top left always opens the start page for
the signed-in role.

## Run it with Docker

You need Docker Desktop.

```bash
cp .env.example .env      # then set a strong ADMIN_PASSWORD
docker compose up --build
```

Open <http://127.0.0.1:8080> and sign in with `ADMIN_EMAIL` and
`ADMIN_PASSWORD` from `.env`. Set `APP_PORT` in `.env` if that port is busy.

## Run it without Docker

You need **JDK 21 or newer** and a PostgreSQL 16 database.

```bash
export JAVA_HOME="/path/to/jdk-21"          # JDK 21+
export SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/studentrecords"
export SPRING_DATASOURCE_USERNAME="student_admin"
export SPRING_DATASOURCE_PASSWORD="change-me-local-only"
export ADMIN_EMAIL="admin@campus.edu"
export ADMIN_PASSWORD="Admin@12345"
./mvnw spring-boot:run
```

Build a jar with `./mvnw clean package`, then run
`java -jar target/student-records-engine.jar`.

If Maven stops with a `release 21` error, `JAVA_HOME` points at an older JDK.

## Screenshots

| Teacher dashboard | Student records |
| --- | --- |
| ![Teacher dashboard](docs/screenshots/teacher_dashboard.jpg) | ![Student records](docs/screenshots/student_records.jpg) |

| Quiz builder | Class analytics |
| --- | --- |
| ![Quiz builder](docs/screenshots/quiz_creation.jpg) | ![Class analytics](docs/screenshots/analytics.jpg) |

| Sign in | Student profile |
| --- | --- |
| ![Sign in](docs/screenshots/login_page.jpg) | ![Student profile](docs/screenshots/student_profile.jpg) |

More images are in `docs/screenshots/`.

## Accounts

Open `/register` from the sign-in page.

- **Student**: public sign-up with a date of birth. The app makes the record.
- **Teacher**: needs the code in `TEACHER_SIGNUP_CODE`
  (default `EduVault-TEACHER-2026`). A blank code closes teacher sign-up.
- The first teacher comes from `ADMIN_EMAIL` and `ADMIN_PASSWORD` on first start.

## Tests

```bash
./mvnw test          # unit tests, no database needed
```

The suite has **68 tests**: service rules, registration, search SQL, grading,
security and page flows. Integration tests need PostgreSQL:

```bash
TEST_DB_URL="jdbc:postgresql://localhost:55432/studentrecords_test" \
TEST_DB_USER="student_admin" \
TEST_DB_PASSWORD="change-me-local-only" \
./mvnw test
```

## Project layout

```
src/main/java/com/studentrecords
├── config/       security, settings, first-teacher setup
├── controller/   web pages
├── dao/          JDBC queries and the sort allowlist
├── dto/          forms, filters, paging
├── model/        data classes
├── security/     login lookup, role redirects
├── service/      rules, exports, demo data
└── util/         SQL, CSV, paging helpers
```

## Settings

| Variable | Default | Use |
| --- | --- | --- |
| `APP_PORT` | `8080` | Host port for the app |
| `POSTGRES_PORT` | `5432` | Host port for PostgreSQL |
| `SPRING_PROFILES_ACTIVE` | `prod` (Docker), `dev` (local) | Settings profile |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | `admin@campus.edu` / empty | First teacher |
| `TEACHER_SIGNUP_CODE` | `EduVault-TEACHER-2026` | Code for teacher sign-up |
| `SEED_DEMO_DATA` | `false` | Add 5,000 sample students on first start |
| `EXPORT_MAX_ROWS` | `20000` | Limit for CSV export |

Keep secrets in `.env` (not in Git) or in your host's secret store.

## Speed

The benchmark seeds 5,000 records. Median times on a local PostgreSQL 16:

| Query | Median |
| --- | --- |
| First page, sorted | 8.45 ms |
| Filtered search (degree + status + text) | 30.56 ms |
| Deep page (offset 3,980) | 19.44 ms |

```bash
./mvnw test -Pperf -Dtest=StudentSearchBenchmarkTest
```

## License

No license yet. Add one before you publish the code.
