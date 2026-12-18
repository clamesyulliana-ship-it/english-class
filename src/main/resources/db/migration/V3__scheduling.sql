CREATE TABLE schedule_versions (
    id uuid PRIMARY KEY,
    group_id uuid NOT NULL REFERENCES teaching_groups (id) ON DELETE RESTRICT,
    valid_from date NOT NULL,
    valid_to date,
    timezone varchar(80) NOT NULL,
    cancellation_notice_hours integer NOT NULL,
    created_by uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT schedule_versions_range_chk CHECK (valid_to IS NULL OR valid_to > valid_from),
    CONSTRAINT schedule_versions_notice_chk CHECK (cancellation_notice_hours >= 0),
    CONSTRAINT schedule_versions_no_overlap EXCLUDE USING gist (
        group_id WITH =,
        daterange(valid_from, COALESCE(valid_to, 'infinity'::date), '[)') WITH &&
    )
);

CREATE INDEX idx_schedule_versions_group ON schedule_versions (group_id, valid_from);

CREATE TABLE schedule_rules (
    id uuid PRIMARY KEY,
    schedule_version_id uuid NOT NULL REFERENCES schedule_versions (id) ON DELETE RESTRICT,
    weekday integer NOT NULL,
    local_start_time time NOT NULL,
    duration_minutes integer NOT NULL,
    CONSTRAINT schedule_rules_weekday_chk CHECK (weekday BETWEEN 1 AND 7),
    CONSTRAINT schedule_rules_duration_chk CHECK (duration_minutes > 0)
);

CREATE INDEX idx_schedule_rules_version ON schedule_rules (schedule_version_id);

CREATE TABLE generation_batches (
    id uuid PRIMARY KEY,
    group_id uuid NOT NULL REFERENCES teaching_groups (id) ON DELETE RESTRICT,
    period date NOT NULL,
    input_fingerprint varchar(64) NOT NULL,
    confirmed_input_snapshot text NOT NULL,
    confirmed_at timestamptz NOT NULL,
    created_by uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT generation_batches_period_chk CHECK (period = date_trunc('month', period)::date),
    CONSTRAINT generation_batches_group_period_unique UNIQUE (group_id, period)
);

CREATE TABLE teacher_blocks (
    id uuid PRIMARY KEY,
    teacher_id uuid NOT NULL REFERENCES teachers (id) ON DELETE RESTRICT,
    starts_at timestamptz NOT NULL,
    ends_at timestamptz NOT NULL,
    reason varchar(500) NOT NULL,
    created_at timestamptz NOT NULL,
    created_by uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT teacher_blocks_range_chk CHECK (ends_at > starts_at)
);

CREATE INDEX idx_teacher_blocks_teacher_start ON teacher_blocks (teacher_id, starts_at);

CREATE TABLE class_sessions (
    id uuid PRIMARY KEY,
    group_id uuid NOT NULL REFERENCES teaching_groups (id) ON DELETE RESTRICT,
    teacher_id uuid NOT NULL REFERENCES teachers (id) ON DELETE RESTRICT,
    starts_at timestamptz NOT NULL,
    ends_at timestamptz NOT NULL,
    timezone_snapshot varchar(80) NOT NULL,
    status varchar(16) NOT NULL,
    capacity_snapshot integer NOT NULL,
    meeting_url_override varchar(500),
    source_rule_id uuid REFERENCES schedule_rules (id) ON DELETE RESTRICT,
    source_local_date date,
    cancellation_notice_hours_snapshot integer NOT NULL,
    shared_notes varchar(4000),
    private_notes varchar(4000),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT class_sessions_status_chk CHECK (status IN ('SCHEDULED', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT class_sessions_range_chk CHECK (ends_at > starts_at),
    CONSTRAINT class_sessions_capacity_chk CHECK (capacity_snapshot > 0),
    CONSTRAINT class_sessions_notice_chk CHECK (cancellation_notice_hours_snapshot >= 0),
    CONSTRAINT class_sessions_source_pair_chk CHECK (
        (source_rule_id IS NULL AND source_local_date IS NULL)
        OR (source_rule_id IS NOT NULL AND source_local_date IS NOT NULL)
    ),
    CONSTRAINT class_sessions_teacher_no_overlap EXCLUDE USING gist (
        teacher_id WITH =,
        tstzrange(starts_at, ends_at, '[)') WITH &&
    ) WHERE (status <> 'CANCELLED')
);

CREATE UNIQUE INDEX ux_session_source_occurrence
    ON class_sessions (source_rule_id, source_local_date)
    WHERE source_rule_id IS NOT NULL;

CREATE INDEX idx_sessions_teacher_start ON class_sessions (teacher_id, starts_at);
CREATE INDEX idx_sessions_group_start ON class_sessions (group_id, starts_at);

CREATE TABLE session_participations (
    id uuid PRIMARY KEY,
    session_id uuid NOT NULL REFERENCES class_sessions (id) ON DELETE RESTRICT,
    enrollment_id uuid REFERENCES enrollments (id) ON DELETE RESTRICT,
    student_id uuid NOT NULL REFERENCES students (id) ON DELETE RESTRICT,
    attendance varchar(16) NOT NULL,
    cancellation_at timestamptz,
    cancellation_actor uuid REFERENCES users (id) ON DELETE RESTRICT,
    cancellation_timing varchar(8),
    cancellation_reason varchar(500),
    billing_kind varchar(16) NOT NULL,
    makeup_entitlement_id uuid,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT participations_attendance_chk CHECK (attendance IN ('EXPECTED', 'ATTENDED', 'NO_SHOW', 'CANCELLED')),
    CONSTRAINT participations_timing_chk CHECK (cancellation_timing IS NULL OR cancellation_timing IN ('EARLY', 'LATE')),
    CONSTRAINT participations_billing_chk CHECK (billing_kind IN ('REGULAR', 'MAKEUP')),
    CONSTRAINT participations_shape_chk CHECK (
        (billing_kind = 'REGULAR' AND enrollment_id IS NOT NULL AND makeup_entitlement_id IS NULL)
        OR (billing_kind = 'MAKEUP' AND makeup_entitlement_id IS NOT NULL)
    ),
    CONSTRAINT participations_session_student_unique UNIQUE (session_id, student_id)
);

CREATE INDEX idx_participations_student ON session_participations (student_id, session_id);
CREATE INDEX idx_participations_session ON session_participations (session_id);
