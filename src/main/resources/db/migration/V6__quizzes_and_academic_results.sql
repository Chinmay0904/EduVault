-- ---------------------------------------------------------------------------
-- V6: quizzes, question bank, timed attempts and graded answers.
-- Correct answers live only on quiz_questions and are never sent to a student
-- until the teacher releases the results.
-- ---------------------------------------------------------------------------

CREATE TABLE quizzes (
    id               BIGSERIAL    PRIMARY KEY,
    title            VARCHAR(160) NOT NULL,
    description      VARCHAR(1000),
    instructions     VARCHAR(1000),
    status           VARCHAR(16)  NOT NULL DEFAULT 'DRAFT'
                     CONSTRAINT ck_quizzes_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'CLOSED')),
    duration_minutes INTEGER      NOT NULL DEFAULT 30
                     CONSTRAINT ck_quizzes_duration CHECK (duration_minutes BETWEEN 1 AND 240),
    total_marks      INTEGER      NOT NULL DEFAULT 0
                     CONSTRAINT ck_quizzes_total_marks CHECK (total_marks >= 0),
    passing_score    INTEGER      NOT NULL DEFAULT 0
                     CONSTRAINT ck_quizzes_passing_score CHECK (passing_score >= 0),
    opens_at         TIMESTAMP,
    closes_at        TIMESTAMP,
    results_released BOOLEAN      NOT NULL DEFAULT FALSE,
    created_by       BIGINT       CONSTRAINT fk_quizzes_author REFERENCES app_users (id) ON DELETE SET NULL,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_quizzes_window CHECK (opens_at IS NULL OR closes_at IS NULL OR closes_at > opens_at)
);

CREATE TABLE quiz_questions (
    id             BIGSERIAL    PRIMARY KEY,
    quiz_id        BIGINT       NOT NULL
                   CONSTRAINT fk_quiz_questions_quiz REFERENCES quizzes (id) ON DELETE CASCADE,
    position       INTEGER      NOT NULL CHECK (position > 0),
    prompt         VARCHAR(1000) NOT NULL,
    option_a       VARCHAR(300) NOT NULL,
    option_b       VARCHAR(300) NOT NULL,
    option_c       VARCHAR(300) NOT NULL,
    option_d       VARCHAR(300) NOT NULL,
    correct_option CHAR(1)      NOT NULL
                   CONSTRAINT ck_quiz_questions_correct CHECK (correct_option IN ('A', 'B', 'C', 'D')),
    marks          INTEGER      NOT NULL DEFAULT 1 CHECK (marks BETWEEN 1 AND 100),
    CONSTRAINT ux_quiz_questions_position UNIQUE (quiz_id, position)
);

CREATE TABLE quiz_attempts (
    id           BIGSERIAL   PRIMARY KEY,
    quiz_id      BIGINT      NOT NULL
                 CONSTRAINT fk_quiz_attempts_quiz REFERENCES quizzes (id) ON DELETE CASCADE,
    student_id   BIGINT      NOT NULL
                 CONSTRAINT fk_quiz_attempts_student REFERENCES students (id) ON DELETE CASCADE,
    started_at   TIMESTAMP   NOT NULL DEFAULT now(),
    deadline_at  TIMESTAMP   NOT NULL,
    submitted_at TIMESTAMP,
    score        INTEGER,
    max_score    INTEGER     NOT NULL DEFAULT 0 CHECK (max_score >= 0),
    passed       BOOLEAN,
    CONSTRAINT ux_quiz_attempts_quiz_student UNIQUE (quiz_id, student_id)
);

CREATE TABLE quiz_answers (
    attempt_id      BIGINT  NOT NULL
                    CONSTRAINT fk_quiz_answers_attempt REFERENCES quiz_attempts (id) ON DELETE CASCADE,
    question_id     BIGINT  NOT NULL
                    CONSTRAINT fk_quiz_answers_question REFERENCES quiz_questions (id) ON DELETE CASCADE,
    selected_option CHAR(1) CONSTRAINT ck_quiz_answers_selected CHECK (selected_option IN ('A', 'B', 'C', 'D')),
    correct         BOOLEAN NOT NULL DEFAULT FALSE,
    marks_awarded   INTEGER NOT NULL DEFAULT 0 CHECK (marks_awarded >= 0),
    PRIMARY KEY (attempt_id, question_id)
);

CREATE INDEX ix_quizzes_status ON quizzes (status);
CREATE INDEX ix_quizzes_window ON quizzes (opens_at, closes_at);
CREATE INDEX ix_quiz_questions_quiz ON quiz_questions (quiz_id, position);
CREATE INDEX ix_quiz_attempts_student ON quiz_attempts (student_id, started_at DESC);
CREATE INDEX ix_quiz_attempts_quiz ON quiz_attempts (quiz_id, submitted_at DESC);

COMMENT ON TABLE quizzes IS 'Teacher-authored assessments with an optional availability window.';
COMMENT ON COLUMN quiz_questions.correct_option IS 'Never exposed to students before results are released.';
COMMENT ON TABLE quiz_attempts IS 'One timed attempt per student per quiz; score is calculated on submit.';
