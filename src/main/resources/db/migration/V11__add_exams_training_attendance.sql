CREATE TABLE scholarship_exam_attempt (
    id UUID PRIMARY KEY,
    application_id UUID NOT NULL REFERENCES scholarship_application(id) ON DELETE RESTRICT,
    form_version_id UUID NOT NULL REFERENCES scholarship_form_version(id) ON DELETE RESTRICT,
    score_percent NUMERIC(5, 2) NOT NULL CHECK (score_percent >= 0 AND score_percent <= 100),
    submitted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT scholarship_exam_attempt_once_uk UNIQUE (application_id, form_version_id)
);

CREATE TABLE scholarship_exam_answer (
    id UUID PRIMARY KEY,
    attempt_id UUID NOT NULL REFERENCES scholarship_exam_attempt(id) ON DELETE CASCADE,
    field_key VARCHAR(64) NOT NULL,
    answer_json TEXT NOT NULL,
    CONSTRAINT scholarship_exam_answer_field_uk UNIQUE (attempt_id, field_key)
);

CREATE TABLE scholarship_training_session (
    id UUID PRIMARY KEY,
    call_id UUID NOT NULL REFERENCES scholarship_call(id) ON DELETE CASCADE,
    name VARCHAR(160) NOT NULL,
    weight NUMERIC(6, 3) NOT NULL CHECK (weight > 0 AND weight <= 100),
    CONSTRAINT scholarship_training_session_name_uk UNIQUE (call_id, name)
);

CREATE TABLE scholarship_training_attendance (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES scholarship_training_session(id) ON DELETE CASCADE,
    student_id UUID NOT NULL REFERENCES app_user(id) ON DELETE RESTRICT,
    marked_by UUID NOT NULL REFERENCES app_user(id) ON DELETE RESTRICT,
    marked_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT scholarship_training_attendance_once_uk UNIQUE (session_id, student_id)
);

CREATE INDEX scholarship_exam_attempt_application_idx ON scholarship_exam_attempt(application_id);
CREATE INDEX scholarship_training_attendance_student_idx ON scholarship_training_attendance(student_id);
