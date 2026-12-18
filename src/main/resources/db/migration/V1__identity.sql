CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE users (
    id uuid PRIMARY KEY,
    normalized_email varchar(320) NOT NULL,
    password_hash varchar(100),
    display_name varchar(200) NOT NULL,
    timezone varchar(80) NOT NULL,
    status varchar(16) NOT NULL,
    security_version integer NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT users_email_unique UNIQUE (normalized_email),
    CONSTRAINT users_status_chk CHECK (status IN ('INVITED', 'ACTIVE', 'DISABLED')),
    CONSTRAINT users_name_chk CHECK (char_length(display_name) > 0),
    CONSTRAINT users_security_chk CHECK (security_version >= 0)
);

CREATE TABLE roles (
    id uuid PRIMARY KEY,
    code varchar(40) NOT NULL,
    description varchar(200) NOT NULL,
    CONSTRAINT roles_code_unique UNIQUE (code)
);

CREATE TABLE permissions (
    id uuid PRIMARY KEY,
    code varchar(80) NOT NULL,
    description varchar(200) NOT NULL,
    CONSTRAINT permissions_code_unique UNIQUE (code)
);

CREATE TABLE user_roles (
    user_id uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    role_id uuid NOT NULL REFERENCES roles (id) ON DELETE RESTRICT,
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE role_permissions (
    role_id uuid NOT NULL REFERENCES roles (id) ON DELETE RESTRICT,
    permission_id uuid NOT NULL REFERENCES permissions (id) ON DELETE RESTRICT,
    PRIMARY KEY (role_id, permission_id)
);

CREATE TABLE refresh_sessions (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    family_id uuid NOT NULL,
    token_hash varchar(64) NOT NULL,
    expires_at timestamptz NOT NULL,
    consumed_at timestamptz,
    revoked_at timestamptz,
    replacement_id uuid,
    created_at timestamptz NOT NULL,
    CONSTRAINT refresh_token_hash_unique UNIQUE (token_hash)
);

CREATE INDEX idx_refresh_user ON refresh_sessions (user_id);
CREATE INDEX idx_refresh_family ON refresh_sessions (family_id);
CREATE INDEX idx_refresh_hash_expiry ON refresh_sessions (token_hash, expires_at);

CREATE TABLE account_tokens (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    purpose varchar(32) NOT NULL,
    token_hash varchar(64) NOT NULL,
    expires_at timestamptz NOT NULL,
    used_at timestamptz,
    created_by uuid REFERENCES users (id) ON DELETE RESTRICT,
    created_at timestamptz NOT NULL,
    CONSTRAINT account_token_hash_unique UNIQUE (token_hash),
    CONSTRAINT account_token_purpose_chk CHECK (purpose IN ('INVITATION', 'PASSWORD_RESET'))
);

CREATE INDEX idx_account_tokens_hash_expiry ON account_tokens (token_hash, expires_at);
