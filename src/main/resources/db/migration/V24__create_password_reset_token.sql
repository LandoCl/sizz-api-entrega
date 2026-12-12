CREATE TABLE password_reset_token (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    code_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_password_reset_token_user_id ON password_reset_token(user_id);
CREATE INDEX idx_password_reset_token_code_hash ON password_reset_token(code_hash);

-- Agregar estado REVIEW al constraint de status de actividades
ALTER TABLE activity
    DROP CONSTRAINT chk_activity_status;

ALTER TABLE activity
    ADD CONSTRAINT chk_activity_status
        CHECK (status IN ('DRAFT', 'PUBLISHED', 'INACTIVE', 'REVIEW'));