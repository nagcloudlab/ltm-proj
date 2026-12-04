// SQL for the transactions table (the transfer history).
const { pool } = require('../config/db');

async function insert(tx, db = pool) {
  await db.query(
    `INSERT INTO transactions (transaction_id, from_account, to_account, amount, status, failure_reason, created_at)
     VALUES ($1, $2, $3, $4, $5, $6, $7)`,
    [tx.transactionId, tx.fromAccount, tx.toAccount, tx.amount, tx.status, tx.failureReason, tx.createdAt]);
}

async function findById(transactionId) {
  const { rows } = await pool.query('SELECT * FROM transactions WHERE transaction_id = $1', [transactionId]);
  return rows[0];
}

module.exports = { insert, findById };
