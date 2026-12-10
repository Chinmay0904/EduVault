-- ---------------------------------------------------------------------------
-- V4: self-service accounts for registrar staff (admin/teacher) and students.
-- Student accounts are linked to exactly one student record.
-- ---------------------------------------------------------------------------

ALTER TABLE app_users DROP CONSTRAINT ck_app_users_role;

ALTER TABLE app_users
    ADD CONSTRAINT ck_app_users_role
    CHECK (role IN ('ROLE_ADMIN', 'ROLE_TEACHER', 'ROLE_STUDENT'));

ALTER TABLE app_users
    ADD COLUMN student_id BIGINT
    CONSTRAINT fk_app_users_student REFERENCES students (id) ON DELETE CASCADE;

-- A student account must point at a student record; staff accounts must not.
ALTER TABLE app_users
    ADD CONSTRAINT ck_app_users_student_link
    CHECK ((role = 'ROLE_STUDENT' AND student_id IS NOT NULL)
        OR (role <> 'ROLE_STUDENT' AND student_id IS NULL));

CREATE UNIQUE INDEX ux_app_users_student_id
    ON app_users (student_id)
    WHERE student_id IS NOT NULL;

-- Emails are compared case-insensitively by the login lookup.
CREATE UNIQUE INDEX ux_app_users_email_lower
    ON app_users (LOWER(email));

COMMENT ON COLUMN app_users.student_id IS 'Student record owned by a ROLE_STUDENT account.';
