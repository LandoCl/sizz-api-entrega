ALTER TABLE scholarship_call DROP CONSTRAINT scholarship_call_status_check;
ALTER TABLE scholarship_call ADD CONSTRAINT scholarship_call_status_check CHECK (status IN ('DRAFT', 'OPEN', 'PAUSED', 'CLOSED'));
