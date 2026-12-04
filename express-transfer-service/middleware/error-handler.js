const { ApiError } = require('../errors/api-error');

// Express knows this is the error handler because it takes 4 arguments.
// Every error ends up here and becomes a problem-detail JSON body.
// eslint-disable-next-line no-unused-vars
function errorHandler(err, req, res, next) {
  let status = 500, errorCode = 'INTERNAL_ERROR';
  let detail = 'An unexpected error occurred; quote the requestId when contacting support';

  if (err instanceof ApiError) {
    ({ status, errorCode } = err);
    detail = err.message;
  } else if (err.type === 'entity.parse.failed') {           // bad JSON from express.json()
    status = 400; errorCode = 'MALFORMED_REQUEST'; detail = 'Request body is not valid JSON';
  } else if (['ECONNREFUSED', 'ETIMEDOUT', '57P01', '57P03'].includes(err.code)
             || /timeout exceeded when trying to connect/i.test(err.message)) {
    status = 503; errorCode = 'DATABASE_UNAVAILABLE'; detail = 'The service is temporarily unavailable; please retry later';
  } else if (err.code === '40P01') {                          // Postgres deadlock_detected
    status = 409; errorCode = 'CONCURRENT_UPDATE'; detail = 'The account is busy with another transfer; please retry';
  }

  const line = `${req.method} ${req.originalUrl} -> ${status} ${errorCode}: ${err.message}`;
  if (status >= 500) {
    // Our problem: full stack trace in the log, never in the response.
    console.error(`${new Date().toISOString()} ERROR [${req.id}] ${line}\n${err.stack}`);
  } else {
    console.warn(`${new Date().toISOString()} WARN  [${req.id}] Request rejected: ${line}`);
  }

  res.status(status).type('application/problem+json').json({
    title: http(status), status, detail, instance: req.originalUrl,
    errorCode, requestId: req.id, timestamp: new Date().toISOString(),
  });
}

const http = (s) => require('node:http').STATUS_CODES[s];

module.exports = errorHandler;
