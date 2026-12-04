-- Dev (H2): clean schema. Must stay equivalent to db/migration/postgresql/V1.
CREATE TABLE accounts (
    account_number  VARCHAR(12)    NOT NULL PRIMARY KEY,
    account_balance NUMERIC(19, 2) NOT NULL,
    version         BIGINT         NOT NULL DEFAULT 0
);

CREATE TABLE transactions (
    transaction_id VARCHAR(36)              NOT NULL PRIMARY KEY,
    from_account   VARCHAR(12)              NOT NULL,
    to_account     VARCHAR(12)              NOT NULL,
    amount         NUMERIC(19, 2)           NOT NULL,
    status         VARCHAR(20)              NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_transactions_from_created ON transactions (from_account, created_at);
CREATE INDEX idx_transactions_to_created   ON transactions (to_account, created_at);
