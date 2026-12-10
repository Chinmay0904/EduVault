-- ---------------------------------------------------------------------------
-- V1: normalized core schema
-- departments <- programs <- students, plus administrator accounts.
-- ---------------------------------------------------------------------------

CREATE TABLE app_users (
    id            BIGSERIAL    PRIMARY KEY,
    email         VARCHAR(160) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(120) NOT NULL,
    role          VARCHAR(32)  NOT NULL DEFAULT 'ROLE_ADMIN'
                  CONSTRAINT ck_app_users_role CHECK (role IN ('ROLE_ADMIN')),
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_app_users_email UNIQUE (email)
);

CREATE TABLE departments (
    id              BIGSERIAL    PRIMARY KEY,
    department_code VARCHAR(16)  NOT NULL,
    department_name VARCHAR(120) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_departments_code UNIQUE (department_code),
    CONSTRAINT ux_departments_name UNIQUE (department_name)
);

CREATE TABLE programs (
    id            BIGSERIAL    PRIMARY KEY,
    department_id BIGINT       NOT NULL
                  CONSTRAINT fk_programs_department REFERENCES departments (id) ON DELETE RESTRICT,
    program_code  VARCHAR(16)  NOT NULL,
    program_name  VARCHAR(120) NOT NULL,
    duration_years SMALLINT    NOT NULL DEFAULT 4
                  CONSTRAINT ck_programs_duration CHECK (duration_years BETWEEN 1 AND 6),
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_programs_code UNIQUE (program_code),
    CONSTRAINT ux_programs_department_name UNIQUE (department_id, program_name)
);

CREATE TABLE students (
    id                  BIGSERIAL    PRIMARY KEY,
    registration_number VARCHAR(32)  NOT NULL,
    first_name          VARCHAR(60)  NOT NULL,
    last_name           VARCHAR(60)  NOT NULL,
    email               VARCHAR(160) NOT NULL,
    phone               VARCHAR(20)  NOT NULL,
    date_of_birth       DATE         NOT NULL,
    program_id          BIGINT       NOT NULL
                        CONSTRAINT fk_students_program REFERENCES programs (id) ON DELETE RESTRICT,
    academic_year       VARCHAR(9)   NOT NULL
                        CONSTRAINT ck_students_academic_year CHECK (academic_year ~ '^[0-9]{4}-[0-9]{4}$'),
    semester            SMALLINT     NOT NULL
                        CONSTRAINT ck_students_semester CHECK (semester BETWEEN 1 AND 8),
    admission_date      DATE         NOT NULL,
    status              VARCHAR(16)  NOT NULL
                        CONSTRAINT ck_students_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'GRADUATED', 'SUSPENDED')),
    address_line1       VARCHAR(160),
    city                VARCHAR(80),
    state               VARCHAR(80),
    postal_code         VARCHAR(12),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_students_registration_number UNIQUE (registration_number),
    CONSTRAINT ck_students_birth_date CHECK (date_of_birth > DATE '1900-01-01'),
    CONSTRAINT ck_students_admission_after_birth CHECK (admission_date > date_of_birth)
);

COMMENT ON TABLE students IS 'Student master records; department is reached through programs to keep the model normalized.';
COMMENT ON COLUMN students.registration_number IS 'Institution-issued unique registration number.';
COMMENT ON COLUMN students.academic_year IS 'Academic year in YYYY-YYYY form, e.g. 2024-2025.';
