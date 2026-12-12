ALTER TABLE app_user ADD COLUMN k40_user_id VARCHAR(20) UNIQUE;

CREATE TABLE guide_attendance (
    id UUID PRIMARY KEY,
    grant_id UUID NOT NULL REFERENCES scholarship_grant(id) ON DELETE RESTRICT,
    work_date DATE NOT NULL,
    punch_count INTEGER NOT NULL CHECK (punch_count >= 0),
    first_punch TIMESTAMP,
    last_punch TIMESTAMP,
    worked_minutes BIGINT NOT NULL DEFAULT 0 CHECK (worked_minutes >= 0),
    status VARCHAR(30) NOT NULL CHECK (status IN ('ABSENT', 'RECORDED', 'INCIDENT', 'RESOLVED_WITH_HOURS', 'RESOLVED_ZERO')),
    explanation VARCHAR(1000),
    resolved_by UUID REFERENCES app_user(id) ON DELETE RESTRICT,
    resolved_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT guide_attendance_grant_date_uk UNIQUE (grant_id, work_date)
);
