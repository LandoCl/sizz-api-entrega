-- V20 — Nuevos campos administrativos y de presentación para actividades (experiencias)

ALTER TABLE activity
    ADD COLUMN max_capacity INTEGER CHECK (max_capacity IS NULL OR max_capacity > 0),
    ADD COLUMN location VARCHAR(100),
    ADD COLUMN target_audience VARCHAR(50),
    ADD COLUMN status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    ADD COLUMN catalog_order INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN color VARCHAR(20),
    ADD COLUMN tag VARCHAR(50),
    ADD COLUMN show_in_catalog BOOLEAN NOT NULL DEFAULT true,
    ADD COLUMN is_reservable BOOLEAN NOT NULL DEFAULT true;

ALTER TABLE activity
    ADD CONSTRAINT chk_activity_status
        CHECK (status IN ('DRAFT', 'PUBLISHED', 'INACTIVE'));

CREATE INDEX idx_activity_catalog_order ON activity (catalog_order) WHERE active = true;