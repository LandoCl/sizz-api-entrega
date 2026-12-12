-- V33 may already be installed. Widen whichever column exists without changing any price.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema() AND table_name = 'event' AND column_name = 'cost_cents'
    ) THEN
        ALTER TABLE event ALTER COLUMN cost_cents TYPE bigint;
    ELSE
        ALTER TABLE event ALTER COLUMN cost TYPE bigint;
    END IF;
END $$;
