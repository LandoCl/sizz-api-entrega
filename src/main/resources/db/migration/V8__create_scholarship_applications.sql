CREATE TABLE scholarship_application (
    id UUID PRIMARY KEY,
    student_id UUID NOT NULL REFERENCES app_user(id) ON DELETE RESTRICT,
    call_id UUID NOT NULL REFERENCES scholarship_call(id) ON DELETE RESTRICT,
    period_id UUID NOT NULL REFERENCES scholarship_period(id) ON DELETE RESTRICT,
    application_type VARCHAR(20) NOT NULL CHECK (application_type IN ('NEW_ENTRY', 'RENEWAL')),
    form_version_id UUID NOT NULL REFERENCES scholarship_form_version(id) ON DELETE RESTRICT,
    status VARCHAR(30) NOT NULL CHECK (status IN ('DRAFT', 'SUBMITTED', 'DOCUMENTS_INCOMPLETE', 'VALIDATED', 'REJECTED', 'AWARDED')),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    submitted_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT scholarship_application_student_period_uk UNIQUE (student_id, period_id)
);

CREATE INDEX scholarship_application_call_status_idx ON scholarship_application(call_id, status);
CREATE INDEX scholarship_application_student_idx ON scholarship_application(student_id, created_at DESC);

CREATE TABLE scholarship_application_answer (
    id UUID PRIMARY KEY,
    application_id UUID NOT NULL REFERENCES scholarship_application(id) ON DELETE CASCADE,
    field_key VARCHAR(64) NOT NULL,
    answer_json TEXT NOT NULL,
    CONSTRAINT scholarship_application_answer_field_uk UNIQUE (application_id, field_key)
);

CREATE TABLE scholarship_application_file (
    id UUID PRIMARY KEY,
    application_id UUID NOT NULL REFERENCES scholarship_application(id) ON DELETE CASCADE,
    field_key VARCHAR(64) NOT NULL,
    storage_key VARCHAR(200) NOT NULL UNIQUE,
    original_name VARCHAR(255) NOT NULL,
    media_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT NOT NULL CHECK (size_bytes > 0 AND size_bytes <= 20971520),
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    review_comment VARCHAR(1000),
    uploaded_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT scholarship_application_file_field_uk UNIQUE (application_id, field_key)
);
