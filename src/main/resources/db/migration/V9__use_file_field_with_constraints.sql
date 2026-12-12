CREATE TABLE scholarship_form_field_file_type (
    field_id UUID NOT NULL REFERENCES scholarship_form_field(id) ON DELETE CASCADE,
    sort_order INTEGER NOT NULL,
    file_type VARCHAR(12) NOT NULL CHECK (file_type IN ('PDF', 'IMAGE')),
    PRIMARY KEY (field_id, sort_order),
    UNIQUE (field_id, file_type)
);

INSERT INTO scholarship_form_field_file_type(field_id, sort_order, file_type)
SELECT id, 0, 'PDF' FROM scholarship_form_field WHERE type IN ('PDF', 'PDF_OR_IMAGE');

INSERT INTO scholarship_form_field_file_type(field_id, sort_order, file_type)
SELECT id, CASE WHEN type = 'PDF_OR_IMAGE' THEN 1 ELSE 0 END, 'IMAGE'
FROM scholarship_form_field WHERE type IN ('IMAGE', 'PDF_OR_IMAGE');

UPDATE scholarship_form_field SET type = 'FILE' WHERE type IN ('PDF', 'IMAGE', 'PDF_OR_IMAGE');

ALTER TABLE scholarship_form_field DROP CONSTRAINT IF EXISTS scholarship_form_field_type_check;
ALTER TABLE scholarship_form_field ADD CONSTRAINT scholarship_form_field_type_check
    CHECK (type IN ('SHORT_TEXT', 'PARAGRAPH', 'NUMBER', 'DATE', 'TIME', 'PHONE', 'EMAIL', 'SINGLE_SELECT', 'MULTI_SELECT', 'YES_NO', 'FILE'));
