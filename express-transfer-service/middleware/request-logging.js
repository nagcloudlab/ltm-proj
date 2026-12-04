const { randomUUID } = require('node:crypto');

// Gives every request an id (or reuses the caller's X-Request-Id), returns it in the
// response header, and writes one access-log line when the response is sent.
function requestLogging(req, res, next) {
  const incoming = req.get('X-Request-Id');
  req.id = incoming && /^[A-Za-z0-9-]{1,64}$/.test(incoming) ? incoming : randomUUID();
  res.set('X-Request-Id', req.id);
  req.log = (msg) => console.log(`${new Date().toISOString()} INFO  [${req.id}] ${msg}`);

  const start = process.hrtime.bigint();
  res.on('finish', () => {
    const ms = Number(process.hrtime.bigint() - start) / 1e6;
    req.log(`${req.method} ${req.originalUrl} -> ${res.statusCode} (${ms.toFixed(0)} ms)`);
  });
  next();
}

module.exports = requestLogging;
