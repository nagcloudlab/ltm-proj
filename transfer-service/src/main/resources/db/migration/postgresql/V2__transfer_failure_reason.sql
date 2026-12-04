-- Transfers are now recorded PENDING, then COMPLETED or FAILED (see UpiTransferService).
ALTER TABLE transactions ADD COLUMN failure_reason VARCHAR(40);
