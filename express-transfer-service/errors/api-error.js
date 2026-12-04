// An error we expect and can explain to the caller: carries an HTTP status and an error code.
class ApiError extends Error {
  constructor(status, errorCode, message) {
    super(message);
    this.status = status;
    this.errorCode = errorCode;
  }
}

const badRequest = (msg) => new ApiError(400, 'INVALID_TRANSFER', msg);
const accountNotFound = (n) => new ApiError(404, 'ACCOUNT_NOT_FOUND', `Account ${n} not found`);
const transferNotFound = (id) => new ApiError(404, 'TRANSFER_NOT_FOUND', `Transfer ${id} not found`);
const insufficientBalance = (n) => new ApiError(422, 'INSUFFICIENT_BALANCE', `Insufficient balance in account ${n}`);

module.exports = { ApiError, badRequest, accountNotFound, transferNotFound, insufficientBalance };
