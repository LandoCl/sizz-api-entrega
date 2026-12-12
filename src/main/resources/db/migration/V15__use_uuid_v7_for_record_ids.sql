-- PostgreSQL 17 compatibility: RFC 9562 timestamp and 74 random bits.
CREATE FUNCTION sizz_uuid_v7() RETURNS uuid
LANGUAGE plpgsql VOLATILE AS $$
DECLARE
    value bytea := uuid_send(gen_random_uuid());
    unix_ms bigint := floor(extract(epoch FROM clock_timestamp()) * 1000)::bigint;
BEGIN
    value := overlay(value placing decode(lpad(to_hex(unix_ms), 12, '0'), 'hex') FROM 1 FOR 6);
    value := set_byte(value, 6, (get_byte(value, 6) & 15) | 112);
    RETURN encode(value, 'hex')::uuid;
END;
$$;

ALTER TABLE activity ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE app_role ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE app_user ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE audit_log ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE event ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE event_notification ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE form_field ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE guide_attendance ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE participant ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE participant_answer ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE refresh_token ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE registration_form ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE reservation ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE reservation_detail ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE reservation_history ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE reservation_notification ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE sale ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE sale_item ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE schedule_template ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_application ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_application_answer ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_application_file ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_call ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_call_form ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_category ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_exam_answer ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_exam_attempt ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_form ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_form_field ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_form_version ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_grant ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_monthly_hours ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_period ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_training_attendance ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE scholarship_training_session ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE shift ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE system_parameter ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE tariff ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE time_slot ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE verification_code ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
ALTER TABLE visitor_type ALTER COLUMN id SET DEFAULT sizz_uuid_v7();
