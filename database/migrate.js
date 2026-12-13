// npm run migrate  ->  applies pending migrations to DATABASE_URL.
// History is written in Flyway's own format, so the Java services accept it on startup.
const fs = require('node:fs');
const path = require('node:path');
const { Client } = require('pg');
const { ROOT, SERVICES, loadMigrations } = require('./migrations');

function connectionConfig() {
  const envFile = path.join(ROOT, '.env');
  if (fs.existsSync(envFile)) process.loadEnvFile(envFile); // real environment variables take priority

  const raw = process.env.DATABASE_URL;
  if (!raw) throw new Error('DATABASE_URL is not set. Put DATABASE_URL=postgresql://... in a .env file.');

  const url = new URL(raw);
  const local = ['localhost', '127.0.0.1'].includes(url.hostname);
  // Hosts without a dot are private network names (Render internal URL, docker compose): no TLS needed.
  const mode = url.searchParams.get('sslmode') || (local || !url.hostname.includes('.') ? 'disable' : 'require');
  url.search = '';
  return {
    connectionString: url.toString(),
    ssl: mode === 'disable' ? false : { rejectUnauthorized: mode.startsWith('verify') },
  };
}

async function migrateService(client, { schema, module }) {
  const history = `${schema}.flyway_schema_history`;
  await client.query(`CREATE SCHEMA IF NOT EXISTS ${schema}`);
  await client.query(`
    CREATE TABLE IF NOT EXISTS ${history} (
      installed_rank INT NOT NULL CONSTRAINT flyway_schema_history_pk PRIMARY KEY,
      version        VARCHAR(50),
      description    VARCHAR(200) NOT NULL,
      type           VARCHAR(20) NOT NULL,
      script         VARCHAR(1000) NOT NULL,
      checksum       INTEGER,
      installed_by   VARCHAR(100) NOT NULL,
      installed_on   TIMESTAMP NOT NULL DEFAULT now(),
      execution_time INTEGER NOT NULL,
      success        BOOLEAN NOT NULL
    )`);
  await client.query(`CREATE INDEX IF NOT EXISTS flyway_schema_history_s_idx ON ${history} (success)`);

  const { rows } = await client.query(`SELECT version, checksum, success FROM ${history}`);
  const applied = new Map(rows.map((r) => [r.version, r]));
  let rank = (await client.query(`SELECT COALESCE(MAX(installed_rank), 0) AS n FROM ${history}`)).rows[0].n;
  let count = 0;

  for (const m of loadMigrations(module)) {
    const done = applied.get(m.version);
    if (done) {
      if (!done.success) throw new Error(`${schema}: ${m.script} is recorded as failed. Repair it before continuing.`);
      if (done.checksum !== m.checksum) {
        throw new Error(`${schema}: ${m.script} was changed after it was applied. Undo the edit and add a new V file.`);
      }
      continue;
    }
    const start = Date.now();
    try {
      await client.query('BEGIN');
      await client.query(`SET LOCAL search_path TO ${schema}, public`);
      await client.query(m.sql);
      await client.query(
        `INSERT INTO ${history} (installed_rank, version, description, type, script, checksum, installed_by, execution_time, success)
         VALUES ($1, $2, $3, 'SQL', $4, $5, current_user, $6, TRUE)`,
        [++rank, m.version, m.description, m.script, m.checksum, Date.now() - start],
      );
      await client.query('COMMIT');
    } catch (error) {
      await client.query('ROLLBACK');
      throw new Error(`${schema}: ${m.script} failed: ${error.message}`);
    }
    console.log(`  applied ${schema}/${m.script}`);
    count++;
  }
  console.log(`${schema}: ${count ? `${count} migration(s) applied` : 'up to date'}`);
}

async function main() {
  const client = new Client(connectionConfig());
  await client.connect();
  try {
    await client.query('SELECT pg_advisory_lock(727274)'); // stops two deploys migrating at once
    for (const service of SERVICES) await migrateService(client, service);
    console.log('Database is ready.');
  } finally {
    await client.end();
  }
}

main().catch((error) => {
  console.error(`Migration failed: ${error.message || error.code}`);
  process.exit(1);
});
