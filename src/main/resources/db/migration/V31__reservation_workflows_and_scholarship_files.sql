-- Permitir múltiples archivos asociados a un mismo campo en solicitudes de becas
ALTER TABLE scholarship_application_file
    DROP CONSTRAINT IF EXISTS scholarship_application_file_field_uk;

-- Creamos un índice no único para optimizar las búsquedas por (application_id, field_key)
CREATE INDEX IF NOT EXISTS idx_scholarship_application_file_app_field
    ON scholarship_application_file (application_id, field_key);

-- Formularios versionados para reservaciones.
CREATE TABLE reservation_form (
    id uuid PRIMARY KEY DEFAULT sizz_uuid_v7(),
    name varchar(200) NOT NULL,
    activity_id uuid REFERENCES activity(id),
    active boolean NOT NULL DEFAULT false,
    created_by uuid REFERENCES app_user(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE reservation_form_version (
    id uuid PRIMARY KEY DEFAULT sizz_uuid_v7(),
    form_id uuid NOT NULL REFERENCES reservation_form(id) ON DELETE CASCADE,
    version_number integer NOT NULL CHECK (version_number > 0),
    schema_json text NOT NULL,
    published boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    published_at timestamptz,
    CONSTRAINT reservation_form_version_number_uk UNIQUE (form_id, version_number)
);

CREATE INDEX idx_reservation_form_scope_active ON reservation_form (activity_id, active);
CREATE UNIQUE INDEX uq_reservation_form_global_active ON reservation_form ((1))
    WHERE active AND activity_id IS NULL;
CREATE UNIQUE INDEX uq_reservation_form_activity_active ON reservation_form (activity_id)
    WHERE active AND activity_id IS NOT NULL;
CREATE INDEX idx_reservation_form_version_published ON reservation_form_version (form_id, published, version_number DESC);

ALTER TABLE reservation
    ADD COLUMN form_version_id uuid REFERENCES reservation_form_version(id),
    ADD COLUMN answers_json text,
    ADD COLUMN privacy_notice_version varchar(100),
    ADD COLUMN privacy_accepted_at timestamptz;

CREATE INDEX idx_reservation_created_by_created_at ON reservation (created_by, created_at DESC);

ALTER TABLE reservation_history
    ADD COLUMN action varchar(30) NOT NULL DEFAULT 'STATUS_CHANGE',
    ADD COLUMN changes_json text;

ALTER TABLE reservation_notification
    ADD COLUMN recipient varchar(320),
    ADD COLUMN last_error varchar(1000),
    ADD COLUMN last_attempt_at timestamptz,
    ADD COLUMN available_at timestamptz NOT NULL DEFAULT now();

CREATE INDEX idx_reservation_notification_retry ON reservation_notification (send_status, available_at)
    WHERE send_status IN ('PENDING', 'FAILED');

CREATE TABLE time_slot_audit (
    id uuid PRIMARY KEY DEFAULT sizz_uuid_v7(),
    time_slot_id uuid NOT NULL REFERENCES time_slot(id) ON DELETE CASCADE,
    action varchar(30) NOT NULL,
    changes_json text,
    user_id uuid REFERENCES app_user(id) ON DELETE SET NULL,
    reason varchar(500),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_time_slot_audit_slot_created_at ON time_slot_audit (time_slot_id, created_at DESC);
