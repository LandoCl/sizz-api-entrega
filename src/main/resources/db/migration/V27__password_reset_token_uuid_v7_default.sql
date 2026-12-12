-- V26 — Establecer default UUID v7 para password_reset_token.id
-- La tabla se creó en V24 sin default; V15 ya se había ejecutado antes.

ALTER TABLE password_reset_token ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
