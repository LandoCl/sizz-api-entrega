CREATE TABLE scholarship_monthly_hours (
    id UUID PRIMARY KEY,
    grant_id UUID NOT NULL REFERENCES scholarship_grant(id) ON DELETE RESTRICT,
    month_number INTEGER NOT NULL CHECK (month_number > 0),
    clock_hours NUMERIC(8, 2) NOT NULL DEFAULT 0 CHECK (clock_hours >= 0),
    extra_hours NUMERIC(8, 2) NOT NULL DEFAULT 0 CHECK (extra_hours >= 0),
    carried_in_hours NUMERIC(8, 2) NOT NULL DEFAULT 0 CHECK (carried_in_hours >= 0),
    carried_out_hours NUMERIC(8, 2) NOT NULL DEFAULT 0 CHECK (carried_out_hours >= 0),
    CONSTRAINT scholarship_monthly_hours_grant_month_uk UNIQUE (grant_id, month_number)
);
