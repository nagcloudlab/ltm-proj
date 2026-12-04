// Loads DB_PASSWORD etc. from .env when the file exists (Node 21+; no dotenv needed).
try { process.loadEnvFile(); } catch { /* no .env: use real environment variables */ }

const express = require('express');
const { pool } = require('./config/db');
const requestLogging = require('./middleware/request-logging');
const errorHandler = require('./middleware/error-handler');
const { ApiError } = require('./errors/api-error');
const transferRoutes = require('./routes/transfer-routes');
const accountRoutes = require('./routes/account-routes');

const app = express();

// 1. request id + access log, for every request
app.use(requestLogging);

// 2. probes: is the process alive / can it serve (database reachable)?
app.get('/livez', (req, res) => res.json({ status: 'UP' }));
app.get('/readyz', async (req, res) => {
  try {
    await pool.query('SELECT 1');
    res.json({ status: 'UP' });
  } catch (err) {
    res.status(503).json({ status: 'DOWN', reason: err.message });
  }
});

// 3. routes (Express 5 sends errors thrown in async handlers to the error handler)
app.use('/api/v1/transfer', transferRoutes);
app.use('/api/v1/accounts', accountRoutes);

// 4. no route matched
app.use((req, res, next) => next(new ApiError(404, 'NOT_FOUND', `No route for ${req.method} ${req.path}`)));

// 5. error handler: must be last
app.use(errorHandler);

const port = Number(process.env.PORT || 3000);

async function start() {
  // Fail at startup, not on the first request, if the database is unreachable.
  try {
    const { rows } = await pool.query('SELECT current_database() AS db, version() AS v');
    console.log(`Connected to Postgres database "${rows[0].db}" (${rows[0].v.split(' ').slice(0, 2).join(' ')})`);
  } catch (err) {
    console.error(`Cannot connect to Postgres at ${process.env.DB_HOST || 'localhost'}:${process.env.DB_PORT || 5432}: ${err.message || err.code}`);
    process.exit(1);
  }
  const server = app.listen(port, () => console.log(`Server is running on port ${port}`));

  // Ctrl+C / docker stop: finish in-flight requests, then close the pool.
  const shutdown = (signal) => {
    console.log(`${signal} received, shutting down`);
    server.close(() => pool.end().then(() => process.exit(0)));
    setTimeout(() => process.exit(1), 10000).unref();
  };
  process.on('SIGINT', shutdown);
  process.on('SIGTERM', shutdown);
}

start();
