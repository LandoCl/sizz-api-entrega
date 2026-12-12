-- Fix reservation_notification.attempts column type from SMALLINT to INTEGER
-- to match Hibernate mapping of Java Integer field.
ALTER TABLE reservation_notification ALTER COLUMN attempts TYPE integer USING attempts::integer;
