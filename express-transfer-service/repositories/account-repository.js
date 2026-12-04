// SQL for the accounts table. Balances are NUMERIC(19,2); pg returns them as strings,
// so money is never turned into a floating-point number.
const { pool } = require('../config/db');

async function findById(accountNumber, db = pool) {
  const { rows } = await db.query(
    'SELECT account_number, account_balance FROM accounts WHERE account_number = $1',
    [accountNumber]);
  return rows[0];
}

// Locks the row until the transaction ends, so two transfers can't both spend the same money.
async function findByIdForUpdate(client, accountNumber) {
  const { rows } = await client.query(
    'SELECT account_number, account_balance FROM accounts WHERE account_number = $1 FOR UPDATE',
    [accountNumber]);
  return rows[0];
}

// The arithmetic happens in Postgres, on exact decimals.
async function addToBalance(client, accountNumber, delta) {
  await client.query(
    'UPDATE accounts SET account_balance = account_balance + $2, version = version + 1 WHERE account_number = $1',
    [accountNumber, delta]);
}

module.exports = { findById, findByIdForUpdate, addToBalance };
