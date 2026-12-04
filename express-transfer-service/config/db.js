// One connection pool for the whole app (like HikariCP in the Spring services).
const { Pool } = require('pg');

const pool = new Pool({
  host: process.env.DB_HOST || 'localhost',
  port: Number(process.env.DB_PORT || 5432),
  database: process.env.DB_NAME || 'mydb',
  user: process.env.DB_USERNAME || 'admin',
  password: process.env.DB_PASSWORD,          // no default: set it in .env
  max: Number(process.env.DB_POOL_MAX || 10),
  connectionTimeoutMillis: 3000,              // fail fast when Postgres is down
  idleTimeoutMillis: 30000,
});

// An idle client lost its connection (e.g. Postgres restarted). Log it; the pool replaces it.
pool.on('error', (err) => console.error('Postgres pool error:', err.message));

// Runs work(client) inside BEGIN ... COMMIT, and rolls back if it throws.
async function withTransaction(work) {
  const client = await pool.connect();
  try {
    await client.query('BEGIN');
    const result = await work(client);
    await client.query('COMMIT');
    return result;
  } catch (err) {
    await client.query('ROLLBACK').catch(() => {});
    throw err;
  } finally {
    client.release();
  }
}

module.exports = { pool, withTransaction };
