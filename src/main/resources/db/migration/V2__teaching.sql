CREATE TABLE teachers (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    display_name varchar(200) NOT NULL,
    timezone varchar(80) NOT NULL,
    active boolean NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT teachers_user_unique UNIQUE (user_id)
);

CREATE TABLE students (
    id uuid PRIMARY KEY,
    user_id uuid REFERENCES users (id) ON DELETE RESTRICT,
    created_by_teacher_id uuid NOT NULL REFERENCES teachers (id) ON DELETE RESTRICT,
    full_name varchar(200) NOT NULL,
    contact_email varchar(320),
    phone varchar(40),
    timezone varchar(80) NOT NULL,
    active boolean NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT students_user_unique UNIQUE (user_id),
    CONSTRAINT students_name_chk CHECK (char_length(full_name) > 0)
);

CREATE INDEX idx_students_teacher ON students (created_by_teacher_id);

CREATE TABLE teaching_groups (
    id uuid PRIMARY KEY,
    teacher_id uuid NOT NULL REFERENCES teachers (id) ON DELETE RESTRICT,
    name varchar(200) NOT NULL,
    modality varchar(16) NOT NULL,
    capacity integer NOT NULL,
    timezone varchar(80) NOT NULL,
    meeting_url varchar(500),
    shared_notice varchar(4000),
    private_notes varchar(4000),
    active boolean NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT groups_modality_chk CHECK (modality IN ('INDIVIDUAL', 'GROUP')),
    CONSTRAINT groups_capacity_chk CHECK (capacity > 0),
    CONSTRAINT groups_individual_capacity_chk CHECK (modality <> 'INDIVIDUAL' OR capacity = 1)
);

CREATE INDEX idx_groups_teacher ON teaching_groups (teacher_id);

CREATE TABLE enrollments (
    id uuid PRIMARY KEY,
    group_id uuid NOT NULL REFERENCES teaching_groups (id) ON DELETE RESTRICT,
    student_id uuid NOT NULL REFERENCES students (id) ON DELETE RESTRICT,
    valid_from date NOT NULL,
    valid_to date,
    status varchar(16) NOT NULL,
    private_notes varchar(4000),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT enrollments_status_chk CHECK (status IN ('ACTIVE', 'PAUSED', 'ENDED')),
    CONSTRAINT enrollments_range_chk CHECK (valid_to IS NULL OR valid_to > valid_from),
    CONSTRAINT enrollments_no_overlap EXCLUDE USING gist (
        group_id WITH =,
        student_id WITH =,
        daterange(valid_from, COALESCE(valid_to, 'infinity'::date), '[)') WITH &&
    )
);

CREATE INDEX idx_enrollments_group ON enrollments (group_id, valid_from);
CREATE INDEX idx_enrollments_student ON enrollments (student_id, valid_from);

CREATE TABLE enrollment_rates (
    id uuid PRIMARY KEY,
    enrollment_id uuid NOT NULL REFERENCES enrollments (id) ON DELETE RESTRICT,
    valid_from date NOT NULL,
    valid_to date,
    hourly_rate numeric(18, 6) NOT NULL,
    currency varchar(3) NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT rates_range_chk CHECK (valid_to IS NULL OR valid_to > valid_from),
    CONSTRAINT rates_amount_chk CHECK (hourly_rate >= 0),
    CONSTRAINT rates_currency_chk CHECK (currency IN ('EUR', 'USD', 'UYU')),
    CONSTRAINT rates_no_overlap EXCLUDE USING gist (
        enrollment_id WITH =,
        daterange(valid_from, COALESCE(valid_to, 'infinity'::date), '[)') WITH &&
    )
);

CREATE INDEX idx_rates_enrollment ON enrollment_rates (enrollment_id, valid_from);

CREATE TABLE student_billing_settings (
    id uuid PRIMARY KEY,
    teacher_id uuid NOT NULL REFERENCES teachers (id) ON DELETE RESTRICT,
    student_id uuid NOT NULL REFERENCES students (id) ON DELETE RESTRICT,
    currency varchar(3) NOT NULL,
    valid_from date NOT NULL,
    valid_to date,
    payment_method varchar(40),
    monthly_fee numeric(14, 2) NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT billing_settings_range_chk CHECK (valid_to IS NULL OR valid_to > valid_from),
    CONSTRAINT billing_settings_fee_chk CHECK (monthly_fee >= 0),
    CONSTRAINT billing_settings_currency_chk CHECK (currency IN ('EUR', 'USD', 'UYU')),
    CONSTRAINT billing_settings_no_overlap EXCLUDE USING gist (
        teacher_id WITH =,
        student_id WITH =,
        currency WITH =,
        daterange(valid_from, COALESCE(valid_to, 'infinity'::date), '[)') WITH &&
    )
);

CREATE INDEX idx_billing_settings_student ON student_billing_settings (teacher_id, student_id, currency, valid_from);
