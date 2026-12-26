CREATE TABLE academic_changes (
    id BIGSERIAL PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students ON DELETE CASCADE,
    old_course VARCHAR(64) NOT NULL,
    new_course VARCHAR(64) NOT NULL,
    old_semester SMALLINT NOT NULL,
    new_semester SMALLINT NOT NULL,
    reason VARCHAR(200),
    changed_by BIGINT REFERENCES app_users ON DELETE SET NULL,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX academic_changes_student_date ON academic_changes(student_id, changed_at DESC);

CREATE TABLE attendance_records (
    id BIGSERIAL PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students ON DELETE CASCADE,
    attendance_date DATE NOT NULL,
    course_code VARCHAR(64) NOT NULL,
    semester SMALLINT NOT NULL CHECK (semester BETWEEN 1 AND 8),
    snapshot_source VARCHAR(16) NOT NULL CHECK (snapshot_source IN ('CURRENT','CORRECTION','ESTIMATED','DEMO')),
    status VARCHAR(8) NOT NULL CHECK (status IN ('PRESENT','ABSENT','LATE','EXCUSED')),
    remarks VARCHAR(200),
    marked_by BIGINT NOT NULL REFERENCES app_users ON DELETE RESTRICT,
    version INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE(student_id, attendance_date)
);
CREATE INDEX attendance_date_roster ON attendance_records(attendance_date, student_id);
CREATE INDEX attendance_course_range ON attendance_records(course_code, semester, attendance_date);
CREATE INDEX attendance_author_date ON attendance_records(marked_by, attendance_date);

CREATE TABLE attendance_changes (
    id BIGSERIAL PRIMARY KEY,
    attendance_id BIGINT NOT NULL REFERENCES attendance_records ON DELETE CASCADE,
    old_status VARCHAR(8) NOT NULL,
    new_status VARCHAR(8) NOT NULL,
    old_remarks VARCHAR(200),
    new_remarks VARCHAR(200),
    changed_by BIGINT NOT NULL REFERENCES app_users ON DELETE RESTRICT,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX attendance_changes_record ON attendance_changes(attendance_id, id DESC);
