ALTER TABLE scholarship_form_field ADD COLUMN correct_answer_json TEXT;
ALTER TABLE scholarship_form_field ADD COLUMN score_weight NUMERIC(8, 3);

ALTER TABLE scholarship_form_field ADD CONSTRAINT scholarship_form_field_score_weight_ck
    CHECK (score_weight IS NULL OR score_weight > 0);
