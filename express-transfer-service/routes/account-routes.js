const express = require('express');
const transferService = require('../services/transfer-service');
const router = express.Router();

// GET /api/v1/accounts/:accountNumber - current balance
router.get('/:accountNumber', async (req, res) => {
  res.json(await transferService.getAccount(req.params.accountNumber));
});

module.exports = router;
