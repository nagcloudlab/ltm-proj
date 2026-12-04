-- Prod (PostgreSQL). Works on an empty database, and also upgrades the
-- accounts table created by the earlier version of transfer-service
-- (no primary key, INTEGER balance, no version column) without losing rows.

CREATE TABLE IF NOT EXISTS accounts (
    account_number  VARCHAR(12),
    account_balance NUMERIC(19, 2)
);

ALTER TABLE accounts ALTER COLUMN account_balance TYPE NUMERIC(19, 2);
ALTER TABLE accounts ALTER COLUMN account_balance SET NOT NULL;
ALTER TABLE accounts ALTER COLUMN account_number  SET NOT NULL;
ALTER TABLE accounts ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conrelid = 'accounts'::regclass AND contype = 'p') THEN
        ALTER TABLE accounts ADD CONSTRAINT accounts_pkey PRIMARY KEY (account_number);
    END IF;
END $$;

CREATE TABLE IF NOT EXISTS transactions (
    transaction_id VARCHAR(36)              NOT NULL PRIMARY KEY,
    from_account   VARCHAR(12)              NOT NULL,
    to_account     VARCHAR(12)              NOT NULL,
    amount         NUMERIC(19, 2)           NOT NULL,
    status         VARCHAR(20)              NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_transactions_from_created ON transactions (from_account, created_at);
CREATE INDEX IF NOT EXISTS idx_transactions_to_created   ON transactions (to_account, created_at);
