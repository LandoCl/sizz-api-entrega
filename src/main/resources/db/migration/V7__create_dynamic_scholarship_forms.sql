CREATE TABLE scholarship_form (
    id UUID PRIMARY KEY,
    name VARCHAR(160) NOT NULL,
    purpose VARCHAR(20) NOT NULL CHECK (purpose IN ('APPLICATION', 'EXAM')),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID NOT NULL REFERENCES app_user(id) ON DELETE RESTRICT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE scholarship_form_version (
    id UUID PRIMARY KEY,
    form_id UUID NOT NULL REFERENCES scholarship_form(id) ON DELETE CASCADE,
    version_number INTEGER NOT NULL CHECK (version_number > 0),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT scholarship_form_version_number_uk UNIQUE (form_id, version_number)
);

CREATE TABLE scholarship_form_field (
    id UUID PRIMARY KEY,
    version_id UUID NOT NULL REFERENCES scholarship_form_version(id) ON DELETE CASCADE,
    field_key VARCHAR(64) NOT NULL,
    label VARCHAR(160) NOT NULL,
    help_text VARCHAR(500),
    type VARCHAR(24) NOT NULL CHECK (type IN ('SHORT_TEXT', 'PARAGRAPH', 'NUMBER', 'DATE', 'TIME', 'PHONE', 'EMAIL', 'SINGLE_SELECT', 'MULTI_SELECT', 'YES_NO', 'PDF', 'IMAGE', 'PDF_OR_IMAGE')),
    required BOOLEAN NOT NULL,
    sort_order INTEGER NOT NULL CHECK (sort_order >= 0),
    min_length INTEGER CHECK (min_length >= 0),
    max_length INTEGER CHECK (max_length > 0),
    min_value NUMERIC(16, 4),
    max_value NUMERIC(16, 4),
    max_file_bytes BIGINT CHECK (max_file_bytes > 0 AND max_file_bytes <= 20971520),
    CONSTRAINT scholarship_form_field_key_uk UNIQUE (version_id, field_key),
    CONSTRAINT scholarship_form_field_lengths_ck CHECK (min_length IS NULL OR max_length IS NULL OR min_length <= max_length),
    CONSTRAINT scholarship_form_field_values_ck CHECK (min_value IS NULL OR max_value IS NULL OR min_value <= max_value)
);

CREATE TABLE scholarship_form_field_option (
    field_id UUID NOT NULL REFERENCES scholarship_form_field(id) ON DELETE CASCADE,
    sort_order INTEGER NOT NULL,
    option_value VARCHAR(160) NOT NULL,
    option_label VARCHAR(160) NOT NULL,
    PRIMARY KEY (field_id, sort_order),
    CONSTRAINT scholarship_form_field_option_value_uk UNIQUE (field_id, option_value)
);

CREATE TABLE scholarship_call_form (
    id UUID PRIMARY KEY,
    call_id UUID NOT NULL REFERENCES scholarship_call(id) ON DELETE CASCADE,
    form_version_id UUID NOT NULL REFERENCES scholarship_form_version(id) ON DELETE RESTRICT,
    application_type VARCHAR(20) CHECK (application_type IN ('NEW_ENTRY', 'RENEWAL')),
    CONSTRAINT scholarship_call_form_version_uk UNIQUE (call_id, form_version_id)
);

CREATE UNIQUE INDEX scholarship_call_form_application_type_uk
    ON scholarship_call_form(call_id, application_type) WHERE application_type IS NOT NULL;
