CREATE TABLE audit_events (
    id uuid PRIMARY KEY,
    actor_id uuid REFERENCES users (id) ON DELETE RESTRICT,
    action varchar(80) NOT NULL,
    entity_type varchar(80) NOT NULL,
    entity_id uuid NOT NULL,
    occurred_at timestamptz NOT NULL,
    correlation_id varchar(80),
    changed_fields text,
    reason varchar(500)
);

CREATE INDEX idx_audit_entity ON audit_events (entity_type, entity_id, occurred_at);
CREATE INDEX idx_audit_actor ON audit_events (actor_id, occurred_at);

CREATE TABLE idempotency_records (
    id uuid PRIMARY KEY,
    actor_id uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    route varchar(200) NOT NULL,
    idempotency_key varchar(200) NOT NULL,
    request_hash varchar(64) NOT NULL,
    response_status integer,
    response_body text,
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    CONSTRAINT idempotency_actor_route_key_unique UNIQUE (actor_id, route, idempotency_key)
);

CREATE INDEX idx_idempotency_expiry ON idempotency_records (expires_at);
