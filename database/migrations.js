// Reads the Flyway migrations of each service. They stay the single source of truth for the schema.
const fs = require('node:fs');
const path = require('node:path');

const ROOT = path.join(__dirname, '..');

// One PostgreSQL schema per service, so all services can share one database.
const SERVICES = [
  { schema: 'auth', module: 'auth-service' },
  { schema: 'inventory', module: 'inventory-service' },
  { schema: 'booking', module: 'booking-service' },
  { schema: 'payment', module: 'payment-service' },
];

// Same algorithm as Flyway: CRC32 over every line without line endings, as a signed 32-bit integer.
const TABLE = Array.from({ length: 256 }, (_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});

function checksum(sql) {
  let crc = 0xffffffff;
  for (const byte of Buffer.from(sql.replace(/^\uFEFF/, '').replace(/\r\n|\r|\n/g, ''), 'utf8')) {
    crc = TABLE[(crc ^ byte) & 0xff] ^ (crc >>> 8);
  }
  return (crc ^ 0xffffffff) | 0;
}

function loadMigrations(module) {
  const dir = path.join(ROOT, module, 'src/main/resources/db/migration');
  return fs
    .readdirSync(dir)
    .map((script) => ({ script, match: /^V(\d+)__(.+)\.sql$/.exec(script) }))
    .filter((f) => f.match)
    .sort((a, b) => Number(a.match[1]) - Number(b.match[1]))
    .map(({ script, match }) => {
      const sql = fs.readFileSync(path.join(dir, script), 'utf8').replace(/^\uFEFF/, '');
      return {
        script,
        version: match[1],
        description: match[2].replace(/_/g, ' '),
        sql,
        checksum: checksum(sql),
      };
    });
}

module.exports = { ROOT, SERVICES, loadMigrations };
