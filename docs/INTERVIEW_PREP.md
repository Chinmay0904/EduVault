# EduVault interview preparation

Use these answers as a starting point. Practise explaining one request from the browser to the database and back.

### 1. What is EduVault?

EduVault is a college application for student records and timed assessments. Teachers manage records and quizzes. Students manage their contact details and see their released results.

### 2. Why did you build it?

I wanted to practise Java using a problem I understand from college. It gave me a reason to combine forms, permissions, SQL and reporting in one application.

### 3. What problem does it solve?

Separate spreadsheets make it easy to lose changes or report a grade against the wrong student. Here, an attempt points directly to a student and a quiz. A teacher can review the names and answers before sharing marks.

### 4. How is the application organized?

A controller receives a browser request, a service checks rules and a DAO runs SQL. Thymeleaf displays the returned data. Follow a search from `StudentController.list` to `StudentService.search` and `JdbcStudentDao.search`.

### 5. Why Java?

Java's type system helps me catch mistakes when I build the project. For example, a date of birth is a `LocalDate`, while a quiz deadline needs both date and time.

### 6. Why Spring Boot?

Spring Boot starts the web server and connects the application's components. `StudentRecordsApplication` is the starting point. Configuration lives under `src/main/resources`.

### 7. What is Spring MVC?

It connects URLs to controller methods. A method can put data in a model and return a template name. For example, `DashboardController` sends real statistics to `dashboard/index.html`.

### 8. What is JDBC?

JDBC lets Java communicate with a database. Spring's `NamedParameterJdbcTemplate` lets me write SQL with names for values, such as `:studentId`. The driver handles those values separately from the SQL text.

### 9. Why JDBC instead of Hibernate?

I wanted to understand joins, filtering, ordering and query costs directly. JDBC keeps these queries visible. The trade-off is that I write the code that converts database rows into Java objects.

### 10. What is a DAO?

A data access object handles database work. `StudentDao` describes operations, while `JdbcStudentDao` implements them with PostgreSQL queries. This also makes service tests easier to isolate.

### 11. What does CRUD mean?

Create adds a record, read retrieves it, update changes it and delete removes it. In EduVault, deleting a student also removes linked quiz attempts and the linked account. The teacher sees a confirmation before deleting.

### 12. How does student registration work?

`RegistrationService` checks the email and password confirmation. An existing student must match the date of birth and have no linked login. Otherwise the service creates a student record and links the new account within the same transaction.

### 13. How do you generate a unique student ID?

`JdbcStudentDao.nextRegistrationNumber` takes the next value from a PostgreSQL sequence and adds the current year. The numeric part has at least four digits. The DAO skips existing numbers and the database enforces uniqueness. Sequence gaps are normal.

### 14. How does login work?

`DbUserDetailsService` looks up the account by email. Spring Security checks the submitted password against a BCrypt hash. A successful login starts an authenticated session and sends the user to their role's dashboard.

### 15. How do you control permissions?

`SecurityConfig` restricts teacher and student routes. `StudentQuizController` also checks the student linked to the current account. This means knowing an attempt number alone does not grant access.

### 16. How does search work?

`JdbcStudentDao` builds conditions for the filters the teacher supplies. PostgreSQL uses case-insensitive text matching, and the application escapes wildcard characters in search values. `SortField` restricts the columns that can appear in the ordering.

### 17. What is pagination?

Pagination returns one small part of the matching records. With 20 rows per page, page two skips 20 and returns the next 20. Sorting by ID when values tie keeps the order predictable.

### 18. How does the quiz timer work?

`QuizService.startAttempt` saves a deadline once and resumes the same attempt on refresh. A unique constraint prevents a second attempt. The browser displays the countdown and saves choices. After the submission grace period, the server ignores new choices and grades saved drafts.

### 19. How are marks calculated and released?

The server compares each choice to its answer key and adds the marks for correct answers. A teacher can adjust individual awards before release. The server checks each limit and recalculates the total and pass status. The release flag controls both answer feedback and student statistics.

### 20. What is a transaction?

A transaction groups operations so they succeed or fail together. If saving a login fails after creating a student, the student insert must roll back. Spring's `@Transactional` manages this boundary.

### 21. What is Flyway?

Flyway applies numbered SQL files and records which ones ran. For example, V6 adds assessment tables and V8 adds drafts. New schema changes belong in new migrations so existing databases can upgrade safely.

### 22. Why use Docker?

Docker packages a consistent runtime. The Dockerfile builds the jar with Java 21 and runs it as a non-root user. Compose starts PostgreSQL and waits for its health check before launching the application.

### 23. How do exports work?

The directory passes the same filters and sorting to both downloads. The DAO streams rows up to a configured limit. `CsvWriter` escapes quotes and protects formula-like values. `PdfExportService` uses OpenPDF for headers, tables and page numbers.

### 24. What was a challenging bug?

A result page hid individual scores while a separate average still included unreleased quizzes. A student with one submission could infer their score. The fix filters the student summary query by release status. `QuizAccessIntegrationTest` checks visibility before and after release.

### 25. What would you improve next?

I would add a grade-change history that records who changed each mark and why. I would also evaluate verified email ownership for account linking and broader font support for PDF reports. These are future improvements.

## Discussing AI assistance

Adapt this to your actual contribution. “I used an AI coding assistant to inspect the repository, implement changes, run tests and draft documentation. I can explain the parts I reviewed and reproduced myself.” Name one concrete example you have personally checked. Be clear about any part you still need to study.
