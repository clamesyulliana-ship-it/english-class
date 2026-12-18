ALTER TABLE users DROP CONSTRAINT users_status_chk;
ALTER TABLE users ADD CONSTRAINT users_status_chk
    CHECK (status IN ('INVITED', 'UNCONFIRMED', 'ACTIVE', 'DISABLED'));

ALTER TABLE account_tokens DROP CONSTRAINT account_token_purpose_chk;
ALTER TABLE account_tokens ADD CONSTRAINT account_token_purpose_chk
    CHECK (purpose IN ('INVITATION', 'PASSWORD_RESET', 'EMAIL_CONFIRMATION'));
