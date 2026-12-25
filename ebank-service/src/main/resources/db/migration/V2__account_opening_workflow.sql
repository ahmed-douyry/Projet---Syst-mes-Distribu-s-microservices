CREATE TABLE account_opening_request (
    id UUID PRIMARY KEY,
    owner_subject VARCHAR(128) NOT NULL,
    account_type VARCHAR(32) NOT NULL CHECK (account_type IN ('CURRENT_ACCOUNT', 'SAVING_ACCOUNT')),
    currency CHAR(3) NOT NULL DEFAULT 'MAD' CHECK (currency IN ('MAD', 'EUR', 'USD')),
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    decision_reason VARCHAR(1000),
    decided_by VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    decided_at TIMESTAMPTZ,
    idempotency_key VARCHAR(128) NOT NULL,
    CONSTRAINT uq_account_request_idempotency UNIQUE(owner_subject, idempotency_key)
);
CREATE INDEX ix_account_request_owner_created ON account_opening_request(owner_subject, created_at DESC);
CREATE INDEX ix_account_request_status_created ON account_opening_request(status, created_at);
CREATE UNIQUE INDEX uq_account_request_one_pending ON account_opening_request(owner_subject) WHERE status='PENDING';
ALTER TABLE bank_account ADD COLUMN IF NOT EXISTS owner_subject VARCHAR(128);
ALTER TABLE bank_account ADD COLUMN IF NOT EXISTS account_number VARCHAR(34);
ALTER TABLE bank_account ADD COLUMN IF NOT EXISTS rib VARCHAR(24);
ALTER TABLE bank_account ADD COLUMN IF NOT EXISTS iban VARCHAR(28);
ALTER TABLE bank_account ADD COLUMN IF NOT EXISTS currency CHAR(3) NOT NULL DEFAULT 'MAD';
ALTER TABLE bank_account ADD COLUMN IF NOT EXISTS status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE';
ALTER TABLE bank_account ADD COLUMN IF NOT EXISTS withdrawal_limit NUMERIC(19,2) NOT NULL DEFAULT 5000;
ALTER TABLE bank_account ADD COLUMN IF NOT EXISTS transfer_limit NUMERIC(19,2) NOT NULL DEFAULT 20000;
ALTER TABLE bank_account ADD COLUMN IF NOT EXISTS overdraft_limit NUMERIC(19,2) NOT NULL DEFAULT 0;
ALTER TABLE bank_account ADD COLUMN IF NOT EXISTS interest_rate NUMERIC(7,4) NOT NULL DEFAULT 0;
ALTER TABLE bank_account ALTER COLUMN balance TYPE NUMERIC(19,2) USING round(balance::numeric, 2);
CREATE UNIQUE INDEX IF NOT EXISTS uq_bank_account_number ON bank_account(account_number) WHERE account_number IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_bank_account_rib ON bank_account(rib) WHERE rib IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_bank_account_iban ON bank_account(iban) WHERE iban IS NOT NULL;
CREATE INDEX IF NOT EXISTS ix_bank_account_owner ON bank_account(owner_subject);
