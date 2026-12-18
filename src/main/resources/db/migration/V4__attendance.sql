CREATE TABLE makeup_entitlements (
    id uuid PRIMARY KEY,
    source_participation_id uuid NOT NULL REFERENCES session_participations (id) ON DELETE RESTRICT,
    student_id uuid NOT NULL REFERENCES students (id) ON DELETE RESTRICT,
    teacher_id uuid NOT NULL REFERENCES teachers (id) ON DELETE RESTRICT,
    duration_minutes integer NOT NULL,
    status varchar(16) NOT NULL,
    resolved_at timestamptz,
    resolution_reason varchar(500),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT makeup_source_unique UNIQUE (source_participation_id),
    CONSTRAINT makeup_status_chk CHECK (status IN ('OPEN', 'RESERVED', 'FULFILLED', 'FORFEITED')),
    CONSTRAINT makeup_duration_chk CHECK (duration_minutes > 0)
);

ALTER TABLE session_participations
    ADD CONSTRAINT participations_makeup_fk
    FOREIGN KEY (makeup_entitlement_id) REFERENCES makeup_entitlements (id) ON DELETE RESTRICT;

CREATE UNIQUE INDEX ux_active_makeup_participation
    ON session_participations (makeup_entitlement_id)
    WHERE makeup_entitlement_id IS NOT NULL
      AND attendance IN ('EXPECTED', 'ATTENDED', 'NO_SHOW');

CREATE INDEX idx_makeup_student_status ON makeup_entitlements (student_id, status);
CREATE INDEX idx_makeup_teacher ON makeup_entitlements (teacher_id, status);

CREATE TABLE change_requests (
    id uuid PRIMARY KEY,
    participation_id uuid NOT NULL REFERENCES session_participations (id) ON DELETE RESTRICT,
    requested_by uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    type varchar(16) NOT NULL,
    proposed_starts_at timestamptz,
    status varchar(16) NOT NULL,
    reason varchar(500) NOT NULL,
    decided_by uuid REFERENCES users (id) ON DELETE RESTRICT,
    decided_at timestamptz,
    decision_reason varchar(500),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT change_requests_type_chk CHECK (type IN ('RESCHEDULE', 'EMERGENCY')),
    CONSTRAINT change_requests_status_chk CHECK (status IN ('OPEN', 'APPROVED', 'REJECTED', 'WITHDRAWN'))
);

CREATE UNIQUE INDEX ux_open_change_request
    ON change_requests (participation_id, type)
    WHERE status = 'OPEN';

CREATE INDEX idx_change_requests_participation ON change_requests (participation_id);

CREATE TABLE session_events (
    id uuid PRIMARY KEY,
    session_id uuid NOT NULL REFERENCES class_sessions (id) ON DELETE RESTRICT,
    participation_id uuid REFERENCES session_participations (id) ON DELETE RESTRICT,
    event_type varchar(60) NOT NULL,
    actor_id uuid REFERENCES users (id) ON DELETE RESTRICT,
    occurred_at timestamptz NOT NULL,
    before_data text,
    after_data text,
    reason varchar(500)
);

CREATE INDEX idx_session_events_session ON session_events (session_id, occurred_at);
