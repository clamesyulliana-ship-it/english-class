CREATE TABLE class_charges (
    id uuid PRIMARY KEY,
    participation_id uuid NOT NULL REFERENCES session_participations (id) ON DELETE RESTRICT,
    teacher_id uuid NOT NULL REFERENCES teachers (id) ON DELETE RESTRICT,
    student_id uuid NOT NULL REFERENCES students (id) ON DELETE RESTRICT,
    billing_period date NOT NULL,
    hourly_rate_snapshot numeric(18, 6) NOT NULL,
    duration_minutes_snapshot integer NOT NULL,
    amount numeric(14, 2) NOT NULL,
    currency varchar(3) NOT NULL,
    created_at timestamptz NOT NULL,
    CONSTRAINT class_charges_participation_unique UNIQUE (participation_id),
    CONSTRAINT class_charges_period_chk CHECK (billing_period = date_trunc('month', billing_period)::date),
    CONSTRAINT class_charges_amount_chk CHECK (amount >= 0),
    CONSTRAINT class_charges_rate_chk CHECK (hourly_rate_snapshot >= 0),
    CONSTRAINT class_charges_duration_chk CHECK (duration_minutes_snapshot > 0),
    CONSTRAINT class_charges_currency_chk CHECK (currency IN ('EUR', 'USD', 'UYU'))
);

CREATE INDEX idx_class_charges_student_period ON class_charges (student_id, billing_period);
CREATE INDEX idx_class_charges_teacher_period ON class_charges (teacher_id, billing_period);

CREATE TABLE class_charge_documents (
    class_charge_id uuid PRIMARY KEY REFERENCES class_charges (id) ON DELETE RESTRICT,
    document_kind varchar(16) NOT NULL,
    CONSTRAINT class_charge_documents_kind_chk CHECK (document_kind IN ('CLASS_ITEM', 'ADJUSTMENT'))
);

CREATE TABLE monthly_statements (
    id uuid PRIMARY KEY,
    teacher_id uuid NOT NULL REFERENCES teachers (id) ON DELETE RESTRICT,
    student_id uuid NOT NULL REFERENCES students (id) ON DELETE RESTRICT,
    billing_period date NOT NULL,
    currency varchar(3) NOT NULL,
    status varchar(16) NOT NULL,
    due_date date NOT NULL,
    issued_at timestamptz,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT statements_status_chk CHECK (status IN ('DRAFT', 'ISSUED', 'VOID')),
    CONSTRAINT statements_period_chk CHECK (billing_period = date_trunc('month', billing_period)::date),
    CONSTRAINT statements_currency_chk CHECK (currency IN ('EUR', 'USD', 'UYU')),
    CONSTRAINT statements_natural_unique UNIQUE (teacher_id, student_id, billing_period, currency)
);

CREATE INDEX idx_statements_student_period ON monthly_statements (student_id, billing_period);
CREATE INDEX idx_statements_teacher_due ON monthly_statements (teacher_id, due_date);

CREATE TABLE statement_items (
    id uuid PRIMARY KEY,
    statement_id uuid NOT NULL REFERENCES monthly_statements (id) ON DELETE RESTRICT,
    kind varchar(16) NOT NULL,
    class_charge_id uuid REFERENCES class_charges (id) ON DELETE RESTRICT,
    description varchar(500) NOT NULL,
    amount numeric(14, 2) NOT NULL,
    snapshot_data text,
    created_at timestamptz NOT NULL,
    CONSTRAINT statement_items_kind_chk CHECK (kind IN ('CLASS', 'FEE', 'ADJUSTMENT')),
    CONSTRAINT statement_items_class_shape_chk CHECK (
        (kind = 'CLASS' AND class_charge_id IS NOT NULL)
        OR (kind <> 'CLASS' AND class_charge_id IS NULL)
    )
);

CREATE UNIQUE INDEX ux_statement_items_charge
    ON statement_items (class_charge_id)
    WHERE class_charge_id IS NOT NULL;

CREATE INDEX idx_statement_items_statement ON statement_items (statement_id);

CREATE TABLE statement_adjustments (
    id uuid PRIMARY KEY,
    statement_id uuid NOT NULL REFERENCES monthly_statements (id) ON DELETE RESTRICT,
    class_charge_id uuid REFERENCES class_charges (id) ON DELETE RESTRICT,
    amount numeric(14, 2) NOT NULL,
    reason varchar(500) NOT NULL,
    created_by uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    created_at timestamptz NOT NULL,
    reverses_adjustment_id uuid UNIQUE REFERENCES statement_adjustments (id) ON DELETE RESTRICT
);

CREATE UNIQUE INDEX ux_statement_adjustments_charge
    ON statement_adjustments (class_charge_id)
    WHERE class_charge_id IS NOT NULL;

CREATE INDEX idx_statement_adjustments_statement ON statement_adjustments (statement_id);

CREATE TABLE payments (
    id uuid PRIMARY KEY,
    teacher_id uuid NOT NULL REFERENCES teachers (id) ON DELETE RESTRICT,
    student_id uuid NOT NULL REFERENCES students (id) ON DELETE RESTRICT,
    amount numeric(14, 2) NOT NULL,
    currency varchar(3) NOT NULL,
    paid_at timestamptz NOT NULL,
    method varchar(40) NOT NULL,
    external_reference varchar(120),
    original_amount numeric(14, 2),
    original_currency varchar(3),
    exchange_rate numeric(18, 6),
    status varchar(16) NOT NULL,
    void_reason varchar(500),
    created_by uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT payments_amount_chk CHECK (amount > 0),
    CONSTRAINT payments_currency_chk CHECK (currency IN ('EUR', 'USD', 'UYU')),
    CONSTRAINT payments_status_chk CHECK (status IN ('RECORDED', 'VOID')),
    CONSTRAINT payments_original_currency_chk CHECK (original_currency IS NULL OR original_currency IN ('EUR', 'USD', 'UYU')),
    CONSTRAINT payments_conversion_chk CHECK (
        (original_amount IS NULL AND original_currency IS NULL AND exchange_rate IS NULL)
        OR (original_amount IS NOT NULL AND original_currency IS NOT NULL AND exchange_rate IS NOT NULL
            AND original_amount > 0 AND exchange_rate > 0)
    )
);

CREATE UNIQUE INDEX ux_payment_external_reference
    ON payments (teacher_id, method, external_reference)
    WHERE external_reference IS NOT NULL;

CREATE INDEX idx_payments_student_paid ON payments (student_id, paid_at);
CREATE INDEX idx_payments_teacher_paid ON payments (teacher_id, paid_at);

CREATE TABLE payment_allocations (
    id uuid PRIMARY KEY,
    payment_id uuid NOT NULL REFERENCES payments (id) ON DELETE RESTRICT,
    statement_id uuid NOT NULL REFERENCES monthly_statements (id) ON DELETE RESTRICT,
    kind varchar(16) NOT NULL,
    amount numeric(14, 2) NOT NULL,
    reverses_allocation_id uuid UNIQUE REFERENCES payment_allocations (id) ON DELETE RESTRICT,
    created_by uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    created_at timestamptz NOT NULL,
    reason varchar(500),
    CONSTRAINT payment_allocations_kind_chk CHECK (
        (kind = 'APPLY' AND amount > 0) OR (kind = 'REVERSE' AND amount < 0)
    )
);

CREATE INDEX idx_payment_allocations_payment ON payment_allocations (payment_id);
CREATE INDEX idx_payment_allocations_statement ON payment_allocations (statement_id);

CREATE OR REPLACE FUNCTION link_class_charge_document() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.class_charge_id IS NOT NULL THEN
        INSERT INTO class_charge_documents (class_charge_id, document_kind)
        VALUES (NEW.class_charge_id, TG_ARGV[0]);
    END IF;
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION unlink_class_charge_document() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.class_charge_id IS NOT NULL THEN
        DELETE FROM class_charge_documents WHERE class_charge_id = OLD.class_charge_id;
    END IF;
    RETURN OLD;
END;
$$;

CREATE TRIGGER statement_items_link_charge
    BEFORE INSERT ON statement_items
    FOR EACH ROW EXECUTE FUNCTION link_class_charge_document('CLASS_ITEM');

CREATE TRIGGER statement_items_unlink_charge
    BEFORE DELETE ON statement_items
    FOR EACH ROW EXECUTE FUNCTION unlink_class_charge_document();

CREATE TRIGGER statement_adjustments_link_charge
    BEFORE INSERT ON statement_adjustments
    FOR EACH ROW EXECUTE FUNCTION link_class_charge_document('ADJUSTMENT');

CREATE OR REPLACE FUNCTION check_class_charge_scope() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    kind text;
    participant_student uuid;
    session_teacher uuid;
BEGIN
    SELECT billing_kind, student_id INTO kind, participant_student
    FROM session_participations WHERE id = NEW.participation_id;
    IF kind <> 'REGULAR' OR participant_student <> NEW.student_id THEN
        RAISE EXCEPTION 'charge must belong to the regular participation' USING ERRCODE = '23514';
    END IF;
    SELECT cs.teacher_id INTO session_teacher
    FROM class_sessions cs
    JOIN session_participations sp ON sp.session_id = cs.id
    WHERE sp.id = NEW.participation_id;
    IF session_teacher <> NEW.teacher_id THEN
        RAISE EXCEPTION 'charge teacher mismatch' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER class_charges_scope
    BEFORE INSERT ON class_charges
    FOR EACH ROW EXECUTE FUNCTION check_class_charge_scope();

CREATE OR REPLACE FUNCTION check_statement_charge_scope() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    charge class_charges%ROWTYPE;
    statement monthly_statements%ROWTYPE;
BEGIN
    IF NEW.class_charge_id IS NULL THEN
        RETURN NEW;
    END IF;
    SELECT * INTO charge FROM class_charges WHERE id = NEW.class_charge_id;
    SELECT * INTO statement FROM monthly_statements WHERE id = NEW.statement_id;
    IF charge.teacher_id <> statement.teacher_id
        OR charge.student_id <> statement.student_id
        OR charge.currency <> statement.currency
        OR charge.billing_period <> statement.billing_period THEN
        RAISE EXCEPTION 'charge and statement scope mismatch' USING ERRCODE = '23514';
    END IF;
    IF TG_TABLE_NAME = 'statement_items' AND NEW.kind = 'CLASS' AND NEW.amount <> charge.amount THEN
        RAISE EXCEPTION 'class line amount mismatch' USING ERRCODE = '23514';
    END IF;
    IF TG_TABLE_NAME = 'statement_adjustments' AND NEW.amount <> charge.amount THEN
        RAISE EXCEPTION 'linked adjustment amount mismatch' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER statement_items_charge_scope
    BEFORE INSERT ON statement_items
    FOR EACH ROW EXECUTE FUNCTION check_statement_charge_scope();

CREATE TRIGGER statement_adjustments_charge_scope
    BEFORE INSERT ON statement_adjustments
    FOR EACH ROW EXECUTE FUNCTION check_statement_charge_scope();

CREATE OR REPLACE FUNCTION check_participation_scope() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    session_group uuid;
    enrollment_student uuid;
    enrollment_group uuid;
    entitlement_student uuid;
    entitlement_teacher uuid;
    session_teacher uuid;
BEGIN
    SELECT group_id, teacher_id INTO session_group, session_teacher
    FROM class_sessions WHERE id = NEW.session_id;
    IF NEW.billing_kind = 'REGULAR' THEN
        SELECT student_id, group_id INTO enrollment_student, enrollment_group
        FROM enrollments WHERE id = NEW.enrollment_id;
        IF enrollment_student <> NEW.student_id OR enrollment_group <> session_group THEN
            RAISE EXCEPTION 'regular participation scope mismatch' USING ERRCODE = '23514';
        END IF;
    ELSE
        SELECT student_id, teacher_id INTO entitlement_student, entitlement_teacher
        FROM makeup_entitlements WHERE id = NEW.makeup_entitlement_id;
        IF entitlement_student <> NEW.student_id OR entitlement_teacher <> session_teacher THEN
            RAISE EXCEPTION 'makeup participation scope mismatch' USING ERRCODE = '23514';
        END IF;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER participations_scope
    BEFORE INSERT OR UPDATE ON session_participations
    FOR EACH ROW EXECUTE FUNCTION check_participation_scope();
