-- Fix schedule_template.day_of_week column type from SMALLINT to INTEGER
-- to match Hibernate mapping of Java Integer field.
ALTER TABLE schedule_template ALTER COLUMN day_of_week TYPE integer USING day_of_week::integer;
