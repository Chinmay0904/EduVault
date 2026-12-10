-- ---------------------------------------------------------------------------
-- V5: one staff role (Teacher) and self-service student registration.
-- New students get an auto-generated registration number, so a default
-- "Undeclared" program is available until a teacher assigns the real one.
-- ---------------------------------------------------------------------------

-- Unify existing administrator accounts into the single teacher role.
ALTER TABLE app_users DROP CONSTRAINT ck_app_users_role;
UPDATE app_users SET role = 'ROLE_TEACHER' WHERE role = 'ROLE_ADMIN';
UPDATE app_users SET full_name = 'System Teacher' WHERE full_name = 'System Administrator';
ALTER TABLE app_users
    ADD CONSTRAINT ck_app_users_role
    CHECK (role IN ('ROLE_TEACHER', 'ROLE_STUDENT'));

-- Placeholder academic home for students who register before a teacher
-- assigns their department and program.
INSERT INTO departments (department_code, department_name)
VALUES ('GEN', 'General Studies')
ON CONFLICT (department_code) DO NOTHING;

INSERT INTO programs (department_id, program_code, program_name, duration_years, active)
SELECT d.id, 'UNDECL', 'Undeclared Program', 4, TRUE
FROM departments d
WHERE d.department_code = 'GEN'
ON CONFLICT (program_code) DO NOTHING;

-- Sequence behind the STU-YYYY-#### registration numbers.
CREATE SEQUENCE IF NOT EXISTS student_registration_seq START WITH 1;
