const { randomUUID } = require('node:crypto');
const { withTransaction } = require('../config/db');
const accounts = require('../repositories/account-repository');
const transactions = require('../repositories/transaction-repository');
const { ApiError, badRequest, accountNotFound, transferNotFound, insufficientBalance } = require('../errors/api-error');

const AMOUNT = /^\d{1,17}(\.\d{1,2})?$/;   // positive, at most 2 decimals; fits NUMERIC(19,2)

function validate({ fromAccount, toAccount, amount } = {}) {
  if (!fromAccount || typeof fromAccount !== 'string') throw badRequest('fromAccount is required');
  if (!toAccount || typeof toAccount !== 'string') throw badRequest('toAccount is required');
  if (fromAccount === toAccount) throw badRequest('fromAccount and toAccount must be different');
  const text = String(amount ?? '');
  if (!AMOUNT.test(text) || Number(text) <= 0) {
    throw badRequest('amount must be a positive number with at most 2 decimals');
  }
  return { fromAccount, toAccount, amount: Number(text).toFixed(2) };
}

async function transfer(request, log) {
  const { fromAccount, toAccount, amount } = validate(request);
  const tx = { transactionId: randomUUID(), fromAccount, toAccount, amount,
               status: 'COMPLETED', failureReason: null, createdAt: new Date() };
  log(`Transfer requested: amount=${amount} from=${fromAccount} to=${toAccount}`);

  try {
    await withTransaction(async (client) => {
      // Lock both rows, lowest account number first, so two opposite transfers can't deadlock.
      const [first, second] = [fromAccount, toAccount].sort();
      const locked = {
        [first]: await accounts.findByIdForUpdate(client, first),
        [second]: await accounts.findByIdForUpdate(client, second),
      };
      if (!locked[fromAccount]) throw accountNotFound(fromAccount);
      if (!locked[toAccount]) throw accountNotFound(toAccount);
      // Compare in cents, as integers: no floating-point surprises.
      if (toCents(locked[fromAccount].account_balance) < toCents(amount)) throw insufficientBalance(fromAccount);

      await accounts.addToBalance(client, fromAccount, `-${amount}`);
      await accounts.addToBalance(client, toAccount, amount);
      await transactions.insert(tx, client);   // same DB transaction: all three writes or none
    });
  } catch (err) {
    // Keep a FAILED record for business refusals, so support can find the attempt in the history.
    if (err instanceof ApiError && err.status === 422) {
      await transactions.insert({ ...tx, status: 'FAILED', failureReason: err.errorCode });
    }
    throw err;
  }

  log(`Transfer completed: transactionId=${tx.transactionId}`);
  return tx;
}

async function getTransfer(transactionId) {
  const row = await transactions.findById(transactionId);
  if (!row) throw transferNotFound(transactionId);
  return {
    transactionId: row.transaction_id, fromAccount: row.from_account, toAccount: row.to_account,
    amount: row.amount, status: row.status, failureReason: row.failure_reason, createdAt: row.created_at,
  };
}

async function getAccount(accountNumber) {
  const row = await accounts.findById(accountNumber);
  if (!row) throw accountNotFound(accountNumber);
  return { accountNumber: row.account_number, balance: row.account_balance };
}

function toCents(decimalText) {
  const [whole, frac = ''] = String(decimalText).split('.');
  return BigInt(whole) * 100n + BigInt((frac + '00').slice(0, 2));
}

module.exports = { transfer, getTransfer, getAccount };
