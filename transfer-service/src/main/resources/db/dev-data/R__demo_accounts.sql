-- Dev only: demo accounts (loaded by Flyway in the dev profile, never in prod).
MERGE INTO accounts (account_number, account_balance, version) KEY (account_number)
VALUES ('123', 1000.00, 0), ('456', 2000.00, 0);
