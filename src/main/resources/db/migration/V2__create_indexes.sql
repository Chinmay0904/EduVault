-- ---------------------------------------------------------------------------
-- V2: indexes chosen from the real query patterns of the application.
-- Every index below is referenced in README.md with the query it serves.
-- ---------------------------------------------------------------------------

-- Trigram search: ILIKE '%term%' on names, email and registration number.
-- Without pg_trgm a leading wildcard forces a sequential scan over 5,000+ rows.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- Duplicate-email protection that ignores letter case.
CREATE UNIQUE INDEX ux_students_email_lower ON students (LOWER(email));

-- Exact filter predicates used by the records page and dashboard counters.
CREATE INDEX ix_students_program_id ON students (program_id);
CREATE INDEX ix_students_status ON students (status);
CREATE INDEX ix_students_academic_year ON students (academic_year);
CREATE INDEX ix_students_semester ON students (semester);

-- Composite index for the most common combined filter (program + year + semester).
CREATE INDEX ix_students_program_year_semester ON students (program_id, academic_year, semester);

-- Sorting and the "recently added" widget.
CREATE INDEX ix_students_created_at ON students (created_at DESC, id DESC);

-- Sorting by admission date with pagination.
CREATE INDEX ix_students_admission_date ON students (admission_date DESC, id DESC);

-- Trigram indexes powering the free-text/contains searches (ILIKE '%...%').
CREATE INDEX ix_students_registration_trgm ON students USING gin (registration_number gin_trgm_ops);
CREATE INDEX ix_students_first_name_trgm ON students USING gin (first_name gin_trgm_ops);
CREATE INDEX ix_students_last_name_trgm ON students USING gin (last_name gin_trgm_ops);
CREATE INDEX ix_students_email_trgm ON students USING gin (email gin_trgm_ops);

-- Filter dropdowns and dashboard aggregation by department.
CREATE INDEX ix_programs_department_id ON programs (department_id);
CREATE INDEX ix_programs_active ON programs (active) WHERE active;

-- Login lookup is case-insensitive.
CREATE INDEX ix_app_users_email_lower ON app_users (LOWER(email));
