ALTER TABLE app_user
    ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT FALSE;

-- Los usuarios ya existentes se activan para no romper accesos actuales
UPDATE app_user SET is_active = TRUE;

-- Relaciona verification_code con app_user en lugar de guardar solo el email
ALTER TABLE verification_code
    ADD COLUMN user_id UUID REFERENCES app_user(id) ON DELETE CASCADE;

-- Índice para búsquedas por user_id
CREATE INDEX idx_verification_code_user_id ON verification_code(user_id);