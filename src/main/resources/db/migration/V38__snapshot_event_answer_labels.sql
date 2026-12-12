ALTER TABLE participant_answer ADD COLUMN field_label varchar(300);

UPDATE participant_answer answer
SET field_label = field.label
FROM form_field field
WHERE field.id = answer.field_id;

ALTER TABLE participant_answer ALTER COLUMN field_label SET NOT NULL;
