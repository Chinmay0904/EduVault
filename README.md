# EduVault

EduVault helps teachers manage student records, attendance and assessments while students follow their own progress.

## 1. Problem Statement

When a college keeps a class list, daily registers and quiz scores in separate files, even a simple report requires matching names across sheets. A course correction can accidentally change an old report. Sharing a spreadsheet also risks showing classmates each other's marks.

## 2. Project Purpose

EduVault connects each academic profile to attendance and quiz results. Teachers can import a class from CSV, review analytics and export reports. Students sign in to see their own history.

<img src="docs/screenshots/dashboard.jpg" alt="Teacher dashboard with daily attendance" width="560">

[Application screenshots](docs/screenshots/) · [Interview questions](docs/INTERVIEW_PREP.md)

## 3. Main Features

**Teachers** can add, edit and delete students, filter the directory, export CSV or PDF, mark a page of attendance, correct entries and download summaries. They can also publish quizzes, review grades and release feedback.

**Students** can register, update contact details, correct their course or semester, filter attendance by month and status, take timed quizzes and see released results.

## 4. How the Project Works

- **Records** — Sign in → add a student or upload CSV → check fields → save to PostgreSQL → search or edit.
- **Attendance** — Choose a date → mark students → save → students see daily entries and their calculated percentage.
- **Corrections** — Open My profile → choose a course or semester → validate → save the change and its history.
- **Quizzes** — Create → publish → attempt → review → release → view results.

## 5. Technology Stack

| Technology | Why it is used |
|---|---|
| Java 21 | Runs the business rules |
| Spring Boot 3.5.3 and MVC | Start the server and handle web requests |
| Spring Security | Checks passwords and permissions |
| Spring JDBC | Runs SQL with named parameters |
| PostgreSQL 16 | Stores linked records |
| Flyway | Applies database changes in order |
| Thymeleaf, Bootstrap, CSS and JavaScript | Build interactive HTML pages |
| Apache Commons CSV | Parses quoted fields and multiline addresses |
| OpenPDF | Produces printable reports |
| Maven and Docker Compose | Build and run the application |

## 6. Architecture

Browser → Controller → Service → DAO → PostgreSQL

When a teacher clicks Save, `AttendanceController` receives the form. `AttendanceService` checks the date and compares submissions with the filtered roster. A data access object (DAO) runs SQL. Here, `AttendanceDao` writes changed rows together. If another teacher saved a conflicting change, the transaction rolls back and the teacher can reload.

## 7. Important Business Logic

- **Accounts** use Spring Security roles and BCrypt. Registration checks email and birth date to link an existing record. For new registrations, a database sequence supplies the number in `STU-YYYY-####`.
- **Import** starts in Students → Import CSV. Replace the example row and keep all 18 headings. Use UTF-8 and YYYY-MM-DD dates. Defaults allow 5 MB and 10,000 rows. Preview checks the file without saving. Existing registrations or emails are skipped unless you choose Update. Conflicting identities and invalid rows appear in a downloadable report. Confirm saves eligible rows after another check. Import creates no logins.
- **Attendance** allows one record per student per date. The percentage is `100 × (present + late) / (present + late + absent)`. Three present, one late and one absent give 80%. Excused and unmarked days have no effect. With no counted days, there is no percentage. The warning threshold defaults to 75%.
- **History** keeps old and new academic values. Existing attendance retains its original course and semester. Backdated entries are labelled estimated when correction history cannot establish prior enrollment.
- **Search** uses filters and approved sort columns. PostgreSQL returns one page at a time. Exports span matching pages up to the configured limit.
- **Quizzes** restore saved choices after refresh. The server grades answers against the key. Teachers can adjust marks within question limits before releasing results.

## 8. Database

| Table | What it stores |
|---|---|
| app_users | Login, role and optional student link |
| departments, programs | Degrees and their courses |
| students | Identity, contact details and course |
| quizzes, quiz_questions | Settings, questions, choices and keys |
| quiz_attempts | One attempt per student and quiz |
| quiz_drafts, quiz_answers | Saved choices and final graded answers |
| academic_changes | Student corrections, reasons and timestamps |
| attendance_records | Daily status, remarks, enrollment and version |
| attendance_changes | Previous and revised entries with editor and time |

## 9. How to Run

Install Git and Docker Desktop with Linux containers. For a fresh checkout in PowerShell, run

```powershell
git clone -b feat/attendance-csv-import-profile-updates https://github.com/Chinmay0904/EduVault.git
Set-Location EduVault
if (!(Test-Path .env)) { Copy-Item .env.example .env }
notepad .env
```

Set `ADMIN_EMAIL` and a strong `ADMIN_PASSWORD` before first startup. Use the same private database password for `POSTGRES_PASSWORD` and `SPRING_DATASOURCE_PASSWORD`. Leave `TEACHER_SIGNUP_CODE` blank to close teacher registration. For local HTTP use `dev`. Production requires HTTPS. Change `APP_PORT` and `POSTGRES_PORT` if needed.

```powershell
docker compose up --build -d
docker compose ps
```

Flyway upgrades existing databases automatically at startup. Keep the existing volume and back it up before upgrading. No manual SQL is needed.

Open [EduVault](http://127.0.0.1:8080) using your chosen app port. Sign in with the first teacher account or choose **Create an account** for students. Changing the environment later does not reset existing passwords.

```powershell
docker compose stop
```

Alternatively install JDK 21, start only the database and run Maven. Use PowerShell 7 and the sample database name, port and user. Adjust these values to match your configuration.

```powershell
docker compose up -d db
$env:SPRING_DATASOURCE_URL='jdbc:postgresql://127.0.0.1:5432/studentrecords'
$env:SPRING_DATASOURCE_USERNAME='student_admin'
$env:SPRING_DATASOURCE_PASSWORD=Read-Host 'Database password' -MaskInput
$env:ADMIN_EMAIL=Read-Host 'Teacher email'
$env:ADMIN_PASSWORD=Read-Host 'Teacher password' -MaskInput
.\mvnw.cmd spring-boot:run
```

Press Ctrl+C to stop Maven.

### Tests

Unit tests check rules in isolation. Integration tests run real SQL. With Docker running, Testcontainers creates a disposable database. Alternatively set `TEST_DB_URL`, `TEST_DB_USER` and `TEST_DB_PASSWORD` for a **dedicated empty test database**. Tests delete rows.

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd clean verify
.\mvnw.cmd test -Pperf "-Dtest=StudentSearchBenchmarkTest"
```

## 10. Interview Introduction

“I built EduVault because keeping student lists, registers and assessments in different files makes reports hard to check. I used Java and Spring Boot for the backend and Thymeleaf for the pages. Teachers can import a CSV, check duplicates before saving and search for a student. They can also mark attendance and review quiz answers before releasing results. Students see their own progress. One design decision was to store the course and semester with each attendance entry. That way, changing a profile preserves earlier reports. Controllers handle requests, services check the rules and JDBC data access classes work with PostgreSQL.”

## 11. One-Minute Revision

| Topic | Answer |
|---|---|
| Purpose | Keep records, attendance and assessments together |
| Backend | Java 21, Spring Boot and JDBC |
| Frontend | Thymeleaf, Bootstrap and JavaScript |
| Database | PostgreSQL with Flyway |
| Architecture | Controller → Service → DAO |
| Authentication | Spring Security and BCrypt |
| CSV import | Validate → preview → skip or update → confirm |
| Attendance | One entry per student per day |
| Formula | (Present + Late) ÷ counted days × 100 |
| Student management | Add, find, edit, delete and export |
| Quiz | Publish → attempt → grade → review → release |
| Startup | `docker compose up --build -d` |
