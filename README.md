# EduVault

EduVault is a Java web application where teachers manage student records and quizzes, and students track their academic progress.

## 1. Problem Statement

A college may keep contact details in spreadsheets, attendance lists in folders and quiz scores in separate files. Finding a student takes time. Copies can disagree. Teachers also spend time matching submissions to students and sharing results privately. EduVault links each attempt to a student record and gives each person a separate sign-in.

## 2. Project Purpose

**Teachers**

- Add, find, edit and delete student records. Export matching rows for reports.
- Write timed quizzes, review automatic grades, adjust marks and release feedback.

**Students**

- Register, check academic details and update contact information.
- Take available quizzes and view their own released results.

![Teacher dashboard](docs/screenshots/dashboard.jpg)

[More screens](docs/screenshots/) · [Interview questions](docs/INTERVIEW_PREP.md)

## 3. How It Works

A teacher can add a student before the student creates a login. A student can also sign up independently.

```mermaid
flowchart LR
  A[Teacher signs in] --> B[Add student] --> C[Save record] --> D[Find or update] --> E[Export]
  F[Create quiz] --> G[Publish] --> H[Student attempts] --> I[Review] --> J[Release] --> K[View result]
  L[Register] --> M[Create or link student ID] --> N[Save account] --> O[Student dashboard]
```

## 4. Technology Stack

| Technology | Why it is used |
|---|---|
| Java 21 | Runs the business rules |
| Spring Boot 3.5.3 and MVC | Start the server and handle web requests |
| Spring Security | Checks passwords and permissions |
| Spring JDBC | Runs SQL with named parameters |
| PostgreSQL 16 | Stores linked records |
| Flyway | Applies database changes in order |
| Thymeleaf, Bootstrap, CSS and JavaScript | Build interactive HTML pages |
| OpenPDF | Produces printable reports |
| Maven and Docker Compose | Build and run the application |

## 5. Architecture

Browser → Controller → Service → DAO → Database

When a teacher searches, `StudentController` receives the filters. `StudentService` checks them. A DAO is a class or interface responsible for database operations. Here, `JdbcStudentDao` asks PostgreSQL for matching rows and a count. Thymeleaf turns the result into an HTML table.

## 6. Important Project Logic

- **Login** uses BCrypt password hashes. Spring Security checks the role on each protected route. Teachers start at `/dashboard` and students at `/student/dashboard`.
- **Registration** checks email and date of birth before linking an existing student. For a new record, a PostgreSQL sequence supplies the number in `STU-YYYY-####`. A transaction makes the record and login succeed or fail together.
- **CRUD** means Create, Read, Update and Delete. Student forms check required fields, dates and the course's degree. Deleting a student also removes their login and attempts.
- **Search** combines text and academic filters. Only approved columns can control sorting. Pagination means displaying a limited number of rows per page. SQL uses a second sort key, the record ID, to break ties.
- **Timing** starts when a student begins. Refreshing restores saved choices and keeps the same deadline. After a 60-second submission grace period, only saved choices count.
- **Grading** compares each selection with the answer key. Teachers can adjust marks within each question's limit. Release makes scores and feedback visible for that quiz.
- **Exports** use the current filters across pages. CSV is for spreadsheets and PDF is for printing. The default limit is 20,000 student rows.

## 7. Database

| Table | What it stores |
|---|---|
| app_users | Login, role and optional student link |
| departments, programs | Degrees and their courses |
| students | Identity, contact details and course |
| quizzes, quiz_questions | Settings, questions, choices and keys |
| quiz_attempts | One attempt per student and quiz |
| quiz_drafts, quiz_answers | Saved choices and final graded answers |

## 8. How to Run the Project

Install Git and Docker Desktop with Linux containers. For a fresh checkout in PowerShell, run

```powershell
git clone -b feat/eduvault-professional-redesign https://github.com/Chinmay0904/EduVault.git
Set-Location EduVault
if (!(Test-Path .env)) { Copy-Item .env.example .env }
notepad .env
```

Set `ADMIN_EMAIL` and a strong `ADMIN_PASSWORD` before first startup. Use the same private database password for `POSTGRES_PASSWORD` and `SPRING_DATASOURCE_PASSWORD`. Leave `TEACHER_SIGNUP_CODE` blank to close teacher registration. For local HTTP use `dev`. Production requires HTTPS. Change `APP_PORT` and `POSTGRES_PORT` if needed.

```powershell
docker compose up --build -d
docker compose ps
```

Open [EduVault](http://127.0.0.1:8080) using your chosen app port. Sign in with the first teacher account or choose **Create an account** for students. Changing the environment later does not reset existing passwords.

```powershell
docker compose stop
```

Alternatively install JDK 21, start only the database and run Maven. This example assumes the sample database name and user.

```powershell
docker compose up -d db
$env:SPRING_DATASOURCE_URL='jdbc:postgresql://127.0.0.1:5432/studentrecords'
$env:SPRING_DATASOURCE_USERNAME='student_admin'
$env:SPRING_DATASOURCE_PASSWORD=Read-Host 'Database password' -MaskInput
$env:ADMIN_EMAIL=Read-Host 'Teacher email'
$env:ADMIN_PASSWORD=Read-Host 'Teacher password' -MaskInput
.\mvnw.cmd spring-boot:run
```

Use PowerShell 7 for masked input. Press Ctrl+C to stop Maven.

## 9. How to Test

Unit tests check rules in isolation. Integration tests run real SQL. With Docker running, Testcontainers creates a disposable database. Alternatively set `TEST_DB_URL`, `TEST_DB_USER` and `TEST_DB_PASSWORD` for a **dedicated empty test database**. Tests delete rows.

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd clean verify
.\mvnw.cmd test -Pperf "-Dtest=StudentSearchBenchmarkTest"
```

## 10. How to Explain This Project in an Interview

“I built EduVault to bring student records and assessments into one college application. I used Java and Spring Boot for the backend, PostgreSQL for storage and Thymeleaf for the pages. Teachers can manage records, combine filters and export reports. I wrote the SQL using JDBC so I could understand how searches and pagination work. Students can register and take a timed quiz. The server stores their deadline and grades their answers. A teacher reviews the submission and decides when to release the result. Spring Security separates teacher and student access, and the application checks who owns each attempt.”

## 11. One-Minute Revision

| Topic | Answer |
|---|---|
| Project | EduVault |
| Problem | Scattered records and manual grading |
| Purpose | Manage students and assessments together |
| Language | Java 21 |
| Backend | Spring Boot, MVC and JDBC |
| Frontend | Thymeleaf, CSS and JavaScript |
| Database | PostgreSQL with Flyway |
| Architecture | Controller → Service → DAO |
| Authentication | Spring Security and BCrypt |
| CRUD | Create, read, update, delete |
| Search | Bound SQL values and approved sorts |
| Pagination | LIMIT and OFFSET |
| Quiz | Create → Publish → Attempt → Review |
| Result | Teacher releases scores |
| Start | docker compose up --build -d |
