const express = require('express');
const transferService = require('../services/transfer-service');
const router = express.Router();

/*
  POST /api/v1/transfer - Initiate a transfer
  request-body: { "fromAccount": "123", "toAccount": "456", "amount": 250 }
  201 response: { "transferId": "...", "status": "COMPLETED", "fromAccount", "toAccount", "amount", "createdAt" }
  errors: 400 INVALID_TRANSFER / MALFORMED_REQUEST, 404 ACCOUNT_NOT_FOUND,
          422 INSUFFICIENT_BALANCE, 503 DATABASE_UNAVAILABLE
*/
router.post('/', express.json(), async (req, res) => {
  const tx = await transferService.transfer(req.body, req.log);
  res.status(201).location(`${req.baseUrl}/${tx.transactionId}`).json({
    transferId: tx.transactionId,
    status: tx.status,
    fromAccount: tx.fromAccount,
    toAccount: tx.toAccount,
    amount: tx.amount,
    createdAt: tx.createdAt,
  });
});

// GET /api/v1/transfer/:id - look up one transfer
router.get('/:id', async (req, res) => {
  res.json(await transferService.getTransfer(req.params.id));
});

module.exports = router;
