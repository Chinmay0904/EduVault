-- Drafts have no grades and are removed on submission.
CREATE TABLE quiz_drafts (
    attempt_id BIGINT REFERENCES quiz_attempts(id) ON DELETE CASCADE,
    question_id BIGINT REFERENCES quiz_questions(id) ON DELETE CASCADE,
    choice CHAR(1) NOT NULL CHECK (choice IN ('A','B','C','D')),
    PRIMARY KEY (attempt_id, question_id)
);
