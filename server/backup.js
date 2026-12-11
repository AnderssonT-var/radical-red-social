// Copias de seguridad de la base de datos (SQLite VACUUM INTO): diarias, se conservan las últimas 14.
const fs = require('fs');
const path = require('path');
const { db } = require('./db');
const DATA_DIR = process.env.DATA_DIR || path.join(__dirname, '..', 'data');
const DIR = path.join(DATA_DIR, 'backups');

function make(file) { db.exec(`VACUUM INTO '${file.replace(/'/g, "''")}'`); return file; }
function daily() {
  try {
    fs.mkdirSync(DIR, { recursive: true });
    const name = `radical-${new Date().toISOString().slice(0, 10)}.db`; const f = path.join(DIR, name);
    if (!fs.existsSync(f)) { make(f); console.log('[backup] creada', name); }
    const all = fs.readdirSync(DIR).filter((x) => /^radical-\d{4}-\d{2}-\d{2}\.db$/.test(x)).sort();
    all.slice(0, Math.max(0, all.length - 14)).forEach((x) => fs.unlink(path.join(DIR, x), () => {}));
  } catch (e) { console.error('[backup] error:', e.message); }
}
function start() { setTimeout(daily, 20000).unref(); setInterval(daily, 6 * 3600e3).unref(); }
module.exports = { start, make, daily, DIR };
