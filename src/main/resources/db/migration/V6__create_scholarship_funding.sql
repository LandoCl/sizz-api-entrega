CREATE TABLE scholarship_period (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL UNIQUE,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    CONSTRAINT scholarship_period_dates_ck CHECK (start_date <= end_date)
);

CREATE TABLE scholarship_category (
    id UUID PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    monthly_amount NUMERIC(14, 2) NOT NULL CHECK (monthly_amount >= 0),
    monthly_hours NUMERIC(7, 2) NOT NULL CHECK (monthly_hours > 0),
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE scholarship_call (
    id UUID PRIMARY KEY,
    period_id UUID NOT NULL REFERENCES scholarship_period(id) ON DELETE RESTRICT,
    name VARCHAR(200) NOT NULL,
    opens_on DATE NOT NULL,
    closes_on DATE NOT NULL,
    duration_months INTEGER NOT NULL CHECK (duration_months > 0),
    total_budget NUMERIC(14, 2) NOT NULL CHECK (total_budget >= 0),
    committed_budget NUMERIC(14, 2) NOT NULL DEFAULT 0 CHECK (committed_budget >= 0 AND committed_budget <= total_budget),
    status VARCHAR(20) NOT NULL CHECK (status IN ('DRAFT', 'OPEN', 'CLOSED')),
    CONSTRAINT scholarship_call_dates_ck CHECK (opens_on <= closes_on)
);

CREATE TABLE scholarship_call_type (
    call_id UUID NOT NULL REFERENCES scholarship_call(id) ON DELETE CASCADE,
    application_type VARCHAR(20) NOT NULL CHECK (application_type IN ('NEW_ENTRY', 'RENEWAL')),
    PRIMARY KEY (call_id, application_type)
);

CREATE TABLE scholarship_call_category (
    call_id UUID NOT NULL REFERENCES scholarship_call(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES scholarship_category(id) ON DELETE RESTRICT,
    PRIMARY KEY (call_id, category_id)
);

CREATE TABLE scholarship_grant (
    id UUID PRIMARY KEY,
    call_id UUID NOT NULL REFERENCES scholarship_call(id) ON DELETE RESTRICT,
    student_id UUID NOT NULL REFERENCES app_user(id) ON DELETE RESTRICT,
    period_id UUID NOT NULL REFERENCES scholarship_period(id) ON DELETE RESTRICT,
    category_id UUID NOT NULL REFERENCES scholarship_category(id) ON DELETE RESTRICT,
    granted_by UUID NOT NULL REFERENCES app_user(id) ON DELETE RESTRICT,
    category_code_snapshot VARCHAR(40) NOT NULL,
    category_name_snapshot VARCHAR(100) NOT NULL,
    monthly_amount_snapshot NUMERIC(14, 2) NOT NULL CHECK (monthly_amount_snapshot >= 0),
    monthly_hours_snapshot NUMERIC(7, 2) NOT NULL CHECK (monthly_hours_snapshot > 0),
    duration_months INTEGER NOT NULL CHECK (duration_months > 0),
    committed_amount NUMERIC(14, 2) NOT NULL CHECK (committed_amount >= 0),
    awarded_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT scholarship_grant_student_period_uk UNIQUE (student_id, period_id),
    CONSTRAINT scholarship_grant_commitment_ck CHECK (committed_amount = monthly_amount_snapshot * duration_months)
);

CREATE INDEX scholarship_call_period_idx ON scholarship_call(period_id);
CREATE INDEX scholarship_grant_call_idx ON scholarship_grant(call_id);
