-- V28 — Agregar flag is_admin_deactivated para distinguir desactivación administrativa
-- de la ausencia de verificación inicial.

ALTER TABLE app_user
    ADD COLUMN is_admin_deactivated BOOLEAN NOT NULL DEFAULT FALSE;

-- Preservar bloqueos históricos: las cuentas inactivas que ya tenían códigos usados
-- estaban bloqueadas por la lógica anterior (findByUserAndUsedTrue). Migrar ese estado
-- al nuevo flag explícito para conservar el bloqueo después de la migración.
UPDATE app_user
    SET is_admin_deactivated = TRUE
    WHERE is_active = FALSE
        AND id IN (
            SELECT DISTINCT vc.user_id
            FROM verification_code vc
            WHERE vc.used = TRUE
        );
